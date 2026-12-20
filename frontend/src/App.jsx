import { useEffect, useState } from 'react'

const DEBOUNCE_MS = 300

export default function App() {
  const [queryInput, setQueryInput] = useState('')
  const [debouncedQuery, setDebouncedQuery] = useState('')
  const [searchMode, setSearchMode] = useState('PREFIX')
  const [category, setCategory] = useState('')
  const [page, setPage] = useState(0)
  const [data, setData] = useState({ items: [], total: 0, totalPages: 0 })
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  // Debounce query input by 300ms and reset to page 0
  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedQuery(queryInput)
      setPage(0)
    }, DEBOUNCE_MS)

    return () => clearTimeout(timer)
  }, [queryInput])

  // Fetch search results; abort previous in-flight request if inputs change
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')

    const params = new URLSearchParams({
      q: debouncedQuery,
      category,
      match: searchMode, // Rename key if your controller uses a different @RequestParam name
      page: String(page),
      size: '20',
    })

    fetch(`/api/products/search?${params.toString()}`, { signal: controller.signal })
      .then(async (res) => {
        if (!res.ok) {
          const body = await res.json().catch(() => null)
          throw new Error(body?.error || `Request failed (${res.status})`)
        }
        return res.json()
      })
      .then((json) => {
        setData(json)
        setLoading(false)
      })
      .catch((err) => {
        if (err.name === 'AbortError') return
        setError(err.message)
        setLoading(false)
      })

    return () => controller.abort()
  }, [debouncedQuery, category, searchMode, page])

  const formatUsd = (cents) => `$${(cents / 100).toFixed(2)}`

  return (
    <main className="container py-4">
      <h1 className="h3 mb-3">Product search</h1>

      <div className="row g-2 mb-3">
        <div className="col-md-6">
          <label htmlFor="search-input" className="form-label">
            Search products
          </label>
          <input
            id="search-input"
            type="text"
            className="form-control"
            value={queryInput}
            onChange={(e) => setQueryInput(e.target.value)}
            placeholder="e.g. alpha"
            maxLength={80}
          />
        </div>

        <div className="col-md-3">
          <label htmlFor="match-select" className="form-label">
            Match
          </label>
          <select
            id="match-select"
            className="form-select"
            value={searchMode}
            onChange={(e) => {
              setSearchMode(e.target.value)
              setPage(0)
            }}
          >
            <option value="PREFIX">Name starts with</option>
            <option value="CONTAINS">Contains (slower)</option>
          </select>
        </div>

        <div className="col-md-3">
          <label htmlFor="category-select" className="form-label">
            Category
          </label>
          <select
            id="category-select"
            className="form-select"
            value={category}
            onChange={(e) => {
              setCategory(e.target.value)
              setPage(0)
            }}
          >
            <option value="">All categories</option>
            <option value="TOOLS">TOOLS</option>
            <option value="OFFICE">OFFICE</option>
            <option value="ELECTRONICS">ELECTRONICS</option>
          </select>
        </div>
      </div>

      {error && (
        <div className="alert alert-danger" role="alert">
          {error}
        </div>
      )}

      {loading && <p className="text-muted">Searching…</p>}

      {!loading && !error && data.items.length === 0 && (
        <div className="alert alert-info">No matching active products found.</div>
      )}

      {data.items.length > 0 && (
        <>
          <p className="text-muted mb-2">{data.total.toLocaleString()} results</p>
          <div className="table-responsive">
            <table className="table table-striped align-middle">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Name</th>
                  <th>Category</th>
                  <th className="text-end">Price</th>
                </tr>
              </thead>
              <tbody>
                {data.items.map((item) => (
                  <tr key={item.id}>
                    <td>{item.id}</td>
                    <td>{item.name}</td>
                    <td>{item.category}</td>
                    <td className="text-end">{formatUsd(item.priceCents)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="d-flex justify-content-between align-items-center">
            <button
              className="btn btn-outline-secondary"
              disabled={page === 0 || loading}
              onClick={() => setPage((p) => p - 1)}
            >
              Previous
            </button>
            <span>
              Page {data.totalPages === 0 ? 0 : page + 1} of {data.totalPages}
            </span>
            <button
              className="btn btn-outline-secondary"
              disabled={page + 1 >= data.totalPages || loading}
              onClick={() => setPage((p) => p + 1)}
            >
              Next
            </button>
          </div>
        </>
      )}
    </main>
  )
}
