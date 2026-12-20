package com.searchapi.controller;

import com.searchapi.exception.GlobalExceptionHandler;
import com.searchapi.model.Category;
import com.searchapi.model.ProductDto;
import com.searchapi.model.SearchResponse;
import com.searchapi.service.InvalidSearchException;
import com.searchapi.service.ProductSearchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductSearchController.class)
@Import(GlobalExceptionHandler.class)
class ProductSearchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductSearchService searchService;

    @Test
    void search_returns200WithPublicDtoFields() throws Exception {
        SearchResponse response = new SearchResponse(
                List.of(new ProductDto("FIX-001", "Alpha Drill", Category.TOOLS, 10000)),
                0, 2, 1, 1
        );
        when(searchService.search("alpha", "TOOLS", "PREFIX", 0, 2)).thenReturn(response);

        mockMvc.perform(get("/api/products/search")
                        .param("q", "alpha")
                        .param("category", "TOOLS")
                        .param("match", "PREFIX")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value("FIX-001"))
                .andExpect(jsonPath("$.items[0].name").value("Alpha Drill"))
                .andExpect(jsonPath("$.items[0].category").value("TOOLS"))
                .andExpect(jsonPath("$.items[0].priceCents").value(10000))
                .andExpect(jsonPath("$.items[0].nameKey").doesNotExist())
                .andExpect(jsonPath("$.items[0].active").doesNotExist())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void search_returns400ForInvalidCategory() throws Exception {
        when(searchService.search("", "TO", "PREFIX", 0, 20))
                .thenThrow(new InvalidSearchException("category must be TOOLS, OFFICE, or ELECTRONICS"));

        mockMvc.perform(get("/api/products/search").param("category", "TO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("category must be TOOLS, OFFICE, or ELECTRONICS"));
    }
    @Test
    void search_returns400ForNonNumericSize() throws Exception {
        mockMvc.perform(get("/api/products/search").param("size", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("size must be a valid integer"));
    }
}
