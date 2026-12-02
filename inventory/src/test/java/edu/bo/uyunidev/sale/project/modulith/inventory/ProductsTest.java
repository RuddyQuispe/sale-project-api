package edu.bo.uyunidev.sale.project.modulith.inventory;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
class ProductsTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyWarehouse() {
        jdbc.update("DELETE FROM products");
    }

    @Test
    void registeredProductStartsWithoutStock() throws Exception {
        String body = mvc.perform(createProduct("SKU-001", "Coffee 500g", "12.50"))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.sku").value("SKU-001"))
                .andExpect(jsonPath("$.name").value("Coffee 500g"))
                .andExpect(jsonPath("$.price").value(12.50))
                .andExpect(jsonPath("$.stock").value(0))
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get(this.locationOf(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("SKU-001"))
                .andExpect(jsonPath("$.stock").value(0));
    }

    @Test
    void skuIsStoredTrimmedAndInUpperCase() throws Exception {
        mvc.perform(createProduct(" sku-001 ", "Coffee 500g", "12.50"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("SKU-001"));
    }

    @Test
    void productsAreListedInRegistrationOrder() throws Exception {
        mvc.perform(createProduct("SKU-001", "Coffee 500g", "12.50")).andExpect(status().isCreated());
        mvc.perform(createProduct("SKU-002", "Tea 100g", "4.00")).andExpect(status().isCreated());

        mvc.perform(get("/api/inventory/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].sku").value("SKU-001"))
                .andExpect(jsonPath("$[1].sku").value("SKU-002"));
    }

    @Test
    void duplicateSkuIsRejected() throws Exception {
        mvc.perform(createProduct("SKU-001", "Coffee 500g", "12.50")).andExpect(status().isCreated());

        mvc.perform(createProduct("SKU-001", "Another coffee", "9.90"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVENTORY_DUPLICATE_SKU"));
        // SKUs are compared trimmed and in upper case
        mvc.perform(createProduct(" sku-001 ", "Another coffee", "9.90"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVENTORY_DUPLICATE_SKU"));
    }

    @Test
    void stockEntriesAddUpInTheWarehouse() throws Exception {
        String location = this.locationOf(mvc.perform(createProduct("SKU-001", "Coffee 500g", "12.50"))
                .andReturn().getResponse().getContentAsString());

        mvc.perform(addStock(location, 10)).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(10));
        mvc.perform(addStock(location, 5)).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(15));

        mvc.perform(get(location)).andExpect(jsonPath("$.stock").value(15));
    }

    @Test
    void unknownProductIsNotFound() throws Exception {
        mvc.perform(get("/api/inventory/products/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVENTORY_PRODUCT_NOT_FOUND"));
        mvc.perform(addStock("/api/inventory/products/999999", 5))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVENTORY_PRODUCT_NOT_FOUND"));
    }

    @Test
    void invalidProductsAndStockEntriesAreRejected() throws Exception {
        mvc.perform(createProduct("", "Coffee 500g", "12.50")).andExpect(status().isBadRequest());
        mvc.perform(createProduct("SKU-001", "", "12.50")).andExpect(status().isBadRequest());
        mvc.perform(createProduct("SKU-001", "Coffee 500g", "-1")).andExpect(status().isBadRequest());
        mvc.perform(createProduct("SKU-001", "Coffee 500g", "0")).andExpect(status().isBadRequest());
        mvc.perform(createProduct("SKU-001", "Coffee 500g", "1.999")).andExpect(status().isBadRequest());

        String location = this.locationOf(mvc.perform(createProduct("SKU-001", "Coffee 500g", "12.50"))
                .andReturn().getResponse().getContentAsString());
        mvc.perform(addStock(location, 0)).andExpect(status().isBadRequest());
        mvc.perform(addStock(location, -3)).andExpect(status().isBadRequest());
        mvc.perform(addStock(location, 1_000_001)).andExpect(status().isBadRequest());
        mvc.perform(get(location)).andExpect(jsonPath("$.stock").value(0));
    }

    private String locationOf(String productJson) {
        Integer id = com.jayway.jsonpath.JsonPath.read(productJson, "$.id");
        return "/api/inventory/products/" + id;
    }

    private static MockHttpServletRequestBuilder createProduct(String sku, String name, String price) {
        return post("/api/inventory/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sku\":\"%s\",\"name\":\"%s\",\"price\":%s}".formatted(sku, name, price));
    }

    private static MockHttpServletRequestBuilder addStock(String productLocation, int quantity) {
        return post(productLocation + "/stock-entries")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":%d}".formatted(quantity));
    }
}
