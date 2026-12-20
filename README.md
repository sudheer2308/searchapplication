# Search Application

## Prerequisites
- Java 17+, Maven 3.9+, Node 20+, Docker
- A small product search: a Spring Boot (Java 17) API on MongoDB and a React + Bootstrap search page. 
- Implements the search requirements of the SearchApp spec. 
- No login, admin features or deployment.

## Run
1. Start MongoDB: `docker compose up -d`
2. Start backend (seeds 50,007 docs on first run): `cd backend && mvn spring-boot:run`
3. Start frontend: `cd frontend && npm install && npm run dev`
4. Open `http://localhost:5173`

## How to Verify
5. Verify in UI (`http://localhost:5173`):
    - `alpha` + `TOOLS` → `FIX-001`, `FIX-002`, `FIX-003` (`FIX-004` excluded)
    - `drill` with `PREFIX` → 0 results; with `CONTAINS` → `FIX-001`, `FIX-002`
    - `A+B` → only `FIX-005`; `.*` → 0 results
    - `GET /api/products/search?category=TO` → HTTP `400`
    - 

### Tests
`cd backend && mvn test`
- `ProductSearchServiceTest`: Unit tests covering query normalization, length/enum/pagination validation, and DTO mapping.
- `ProductSearchControllerTest`: `@WebMvcTest` slice tests verifying JSON contract, public DTO fields, and HTTP `400` error handling.
- `ProductSearchIntegrationTest`: `@SpringBootTest` against isolated `catalog_test` DB reusing `DataSeeder.fixtures()` to verify `PREFIX`, `CONTAINS`, literal special chars (`A+B`, `.*`), inactive filtering, deterministic sorting, and out-of-range pagination.

### Frontend (`React` + `Vite` + `Bootstrap`)
- **3-column filter bar:** Search input (`maxLength={80}`), Match mode dropdown (`Name starts with` / `Contains (slower)`), and Category dropdown.
- **Concurrency & UX:** 300 ms debounce on query input, `AbortController` to cancel stale in-flight requests, automatic page reset on filter changes, USD price formatting, Previous/Next pagination, and loading/empty/error states.
- **Dev proxy:** Configured Vite `/api` proxy to `http://localhost:8081`.

## AI Tools used
- claude , Geminiai

## Design Choices & Rationale

| Element | Design Chosen | Why |
| --- | --- | --- |
| **Database** | **MongoDB** (single `products` collection) | Product documents are self-contained (no joins needed on reads), schema stays flexible for future category-specific attributes, and compound B-tree indexes handle prefix range scans cleanly. |
| **Case-Insensitive Search Field** | **Precomputed `nameKey`** (`name.toLowerCase(Locale.ROOT)`) stored at write time | Avoids runtime collation/case-folding overhead and lets MongoDB perform fast, standard index lookups regardless of user casing. |
| **Prefix Search (`PREFIX`)** | **Literal range query** (`gte(term)` / `lt(term + "\uffff")`) | Uses a B-tree index range scan (`IXSCAN`) instead of regex, keeping special characters like `A+B` and `.*` literal and avoiding regex backtracking overhead. |
| **Contains Search (`CONTAINS`)** | **Unanchored regex with `Pattern.quote(term)`** | Enables substring matching without introducing extra search infrastructure while keeping special characters literal and preventing regex injection. |
| **Indexes** | **Compound indexes** (`{ active, nameKey, _id }` and `{ active, category, nameKey, _id }`) | Supports equality filtering (`active`, optional `category`), range scanning (`nameKey`), and deterministic sorting (`_id`) in a single index traversal. |
| **Deterministic Sorting** | **`nameKey ASC, _id ASC`** | Guarantees stable tie-breaking across pages when multiple products share the same name (e.g., `FIX-001` before `FIX-002`). |
| **Pagination** | **DB-side offset pagination** (`skip` / `limit`) with explicit `total` and `totalPages` | Keeps the API stateless, supports direct page navigation, and avoids loading 50,007 documents into JVM memory. |
| **DTO Projection / Mapping** | **`ProductDto`** returned in `SearchResponse` | Decouples the public API contract from persistence entities and prevents internal fields (`nameKey`, `active`) from leaking to clients. |
| **Validation & Error Handling** | **Strict enum/range checks + `@RestControllerAdvice` (`GlobalExceptionHandler`)** | Rejects invalid categories, search modes, oversized queries (>80 chars), and bad pagination/types with clean HTTP `400` JSON errors instead of `500` stack traces. |
| **Data Seeding** | **`ApplicationRunner` (`DataSeeder`)** gated by `app.seed.enabled=true`, batch inserts of `5,000` | Guarantees idempotent startup seeding of the 50,007 documents when the collection is empty, and lets tests disable seeding cleanly for fast runs. |
| **Frontend Framework** | **React + Vite + Bootstrap** | Lightweight SPA scaffold with fast HMR and minimal boilerplate compared to heavier SSR frameworks like Next.js. |
| **API Routing in Dev** | **Vite `/api` proxy** forwarding to `http://localhost:8081` | Allows relative `/api/products/search` calls from React without configuring CORS on the Spring Boot backend during local development. |
| **Search UX & Concurrency** | **300 ms debounce + `AbortController`** + page reset on filter change | Prevents firing an API call on every keystroke and cancels stale in-flight requests so older, slower responses never overwrite newer results. |
| **Testing Strategy** | **Unit (`Mockito`) + Web Slice (`@WebMvcTest`) + Integration (`@SpringBootTest` with isolated `catalog_test` DB)** | Balances fast feedback on business logic and HTTP `400`/JSON contracts with end-to-end verification of MongoDB queries using the 7 shared `DataSeeder.fixtures()`. |


### Why MongoDB Over a Relational Database?
For a product catalog search service, **MongoDB** was chosen primarily for its document model and straightforward local setup, though a relational database like PostgreSQL would also work well here.

- **Self-contained documents (no joins on reads):** Each product contains all searchable and displayable fields (`id`, `name`, `nameKey`, `category`, `priceCents`, `active`) in one document. Search queries read from a single collection without joining category or attribute tables.
- **Flexible schema for future catalog growth:** Product catalogs commonly evolve with category-specific attributes (e.g., voltage for `ELECTRONICS`, material for `TOOLS`, paper size for `OFFICE`). MongoDB handles sparse or varying fields naturally without frequent `ALTER TABLE` migrations.
- **Fast bulk seeding & compound B-tree indexing:** Batch inserts of 50,007 documents run quickly out of the box, and compound indexes (`{ active, nameKey, _id }` and `{ active, category, nameKey, _id }`) support deterministic prefix range scans cleanly.
- **Horizontal scaling path:** When read volume or catalog size outgrows a single node, MongoDB supports replica sets for read scaling and sharding by category/tenant.

*Honest trade-off:* Because this dataset is currently flat and structured (50,007 uniform rows), **PostgreSQL** with a standard B-tree index (or `pg_trgm` / `tsvector` for `CONTAINS` and full-text search) would perform similarly and offer stronger multi-table joins and ACID transactions if the app later adds orders, inventory, or strict relational integrity.


### Why Kafka (Future Scaling)
Kafka is not needed for the current read-only catalog, but it becomes valuable when the system evolves to handle frequent catalog mutations alongside a dedicated search index (e.g., Elasticsearch) and caching (Redis):
- **Async Search Indexing:** Decouples product writes (MongoDB) from index updates (Elasticsearch) and cache invalidation (Redis).
- **Fault Tolerance & Replay:** Buffers events during search engine outages and supports rebuilding search indices by replaying offsets.
- **Multiple Consumers:** Lets analytics, audit logging, and notification services subscribe to `product-events` independently without coupling them to the catalog API.

*Alternative:* For MongoDB-to-Elasticsearch syncing alone, **MongoDB Change Streams** (or CDC via Debezium) avoids manual dual-write complexity.