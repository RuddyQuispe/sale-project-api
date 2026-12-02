package edu.bo.uyunidev.sale.project.modulith.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
class OrdersTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyDatabase() {
        this.jdbc.update("DELETE FROM order_detail");
        this.jdbc.update("DELETE FROM orders");
        this.jdbc.update("DELETE FROM products");
    }

    @Test
    void confirmedOrderKeepsUnitPricesAndDecrementsStock() throws Exception {
        Long coffee = this.productWithStock("SKU-001", "12.50", 10);
        Long tea = this.productWithStock("SKU-002", "4.00", 5);

        String body = this.mvc.perform(placeOrder("[{\"productId\":%d,\"quantity\":3},{\"productId\":%d,\"quantity\":5}]".formatted(coffee, tea)))
                .andExpect(status().isCreated())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(jsonPath("$.total").value(57.50))
                .andExpect(jsonPath("$.details.length()").value(2))
                .andExpect(jsonPath("$.details[0].productId").value(coffee))
                .andExpect(jsonPath("$.details[0].quantity").value(3))
                .andExpect(jsonPath("$.details[0].unitPrice").value(12.50))
                .andExpect(jsonPath("$.details[1].productId").value(tea))
                .andExpect(jsonPath("$.details[1].quantity").value(5))
                .andExpect(jsonPath("$.details[1].unitPrice").value(4.00))
                .andReturn().getResponse().getContentAsString();

        assertThat(this.stockOf(coffee)).isEqualTo(7);
        assertThat(this.stockOf(tea)).isZero();
        Integer orderId = JsonPath.read(body, "$.id");
        this.mvc.perform(get("/api/orders/" + orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(57.50))
                .andExpect(jsonPath("$.details.length()").value(2));
        this.mvc.perform(get("/api/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(orderId))
                .andExpect(jsonPath("$[0].details.length()").value(2));
    }

    /** All or nothing: the line that had stock is not decremented either, and no order is stored. */
    @Test
    void orderIsRejectedWhenAnyLineLacksStock() throws Exception {
        Long coffee = this.productWithStock("SKU-001", "12.50", 10);
        Long tea = this.productWithStock("SKU-002", "4.00", 2);

        this.mvc.perform(placeOrder("[{\"productId\":%d,\"quantity\":3},{\"productId\":%d,\"quantity\":5}]".formatted(coffee, tea)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVENTORY_INSUFFICIENT_STOCK"));

        assertThat(this.stockOf(coffee)).isEqualTo(10);
        assertThat(this.stockOf(tea)).isEqualTo(2);
        this.mvc.perform(get("/api/orders")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void orderWithAnUnknownProductIsRejected() throws Exception {
        Long coffee = this.productWithStock("SKU-001", "12.50", 10);

        this.mvc.perform(placeOrder("[{\"productId\":%d,\"quantity\":3},{\"productId\":999999,\"quantity\":1}]".formatted(coffee)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVENTORY_PRODUCT_NOT_FOUND"));

        assertThat(this.stockOf(coffee)).isEqualTo(10);
        this.mvc.perform(get("/api/orders")).andExpect(jsonPath("$.length()").value(0));
    }

    /** The product rows are locked, so two simultaneous orders cannot both take the last unit. */
    @Test
    void lastUnitIsSoldOnlyOnce() throws Exception {
        Long coffee = this.productWithStock("SKU-001", "12.50", 1);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> order = () -> {
            start.await();
            return this.mvc.perform(placeOrder("[{\"productId\":%d,\"quantity\":1}]".formatted(coffee)))
                    .andReturn().getResponse().getStatus();
        };

        List<Integer> statuses;
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> results = List.of(executor.submit(order), executor.submit(order));
            start.countDown();
            statuses = List.of(results.get(0).get(), results.get(1).get());
        }

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(this.stockOf(coffee)).isZero();
        this.mvc.perform(get("/api/orders")).andExpect(jsonPath("$.length()").value(1));
    }

    /** Rows are locked in id order whatever the item order, so orders listing shared products in opposite order never deadlock. */
    @Test
    void ordersWithSharedProductsInOppositeOrderBothSucceed() throws Exception {
        Long coffee = this.productWithStock("SKU-001", "12.50", 100);
        Long tea = this.productWithStock("SKU-002", "4.00", 100);
        String coffeeThenTea = "[{\"productId\":%d,\"quantity\":1},{\"productId\":%d,\"quantity\":1}]".formatted(coffee, tea);
        String teaThenCoffee = "[{\"productId\":%d,\"quantity\":1},{\"productId\":%d,\"quantity\":1}]".formatted(tea, coffee);

        // Several rounds, so the two transactions get many chances to interleave
        int rounds = 10;
        for (int round = 0; round < rounds; round++) {
            CountDownLatch start = new CountDownLatch(1);
            List<Callable<Integer>> orders = List.of(coffeeThenTea, teaThenCoffee).stream()
                    .<Callable<Integer>>map(items -> () -> {
                        start.await();
                        return this.mvc.perform(placeOrder(items)).andReturn().getResponse().getStatus();
                    })
                    .toList();
            try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
                List<Future<Integer>> results = orders.stream().map(executor::submit).toList();
                start.countDown();
                assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactly(201, 201);
            }
        }

        assertThat(this.stockOf(coffee)).isEqualTo(100 - 2 * rounds);
        assertThat(this.stockOf(tea)).isEqualTo(100 - 2 * rounds);
    }

    @Test
    void unknownOrderIsNotFound() throws Exception {
        this.mvc.perform(get("/api/orders/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
    }

    @Test
    void invalidOrdersAreRejected() throws Exception {
        Long coffee = this.productWithStock("SKU-001", "12.50", 10);

        this.mvc.perform(placeOrder("[]")).andExpect(status().isBadRequest());
        this.mvc.perform(placeOrder("[{\"quantity\":1}]")).andExpect(status().isBadRequest());
        this.mvc.perform(placeOrder("[{\"productId\":%d,\"quantity\":0}]".formatted(coffee))).andExpect(status().isBadRequest());
        this.mvc.perform(placeOrder("[{\"productId\":%d,\"quantity\":1000001}]".formatted(coffee))).andExpect(status().isBadRequest());
        this.mvc.perform(placeOrder("[{\"productId\":%d,\"quantity\":1},{\"productId\":%d,\"quantity\":2}]".formatted(coffee, coffee)))
                .andExpect(status().isBadRequest());
        String tooManyItems = String.join(",", java.util.Collections.nCopies(51, "{\"productId\":%d,\"quantity\":1}".formatted(coffee)));
        this.mvc.perform(placeOrder("[" + tooManyItems + "]")).andExpect(status().isBadRequest());

        assertThat(this.stockOf(coffee)).isEqualTo(10);
        this.mvc.perform(get("/api/orders")).andExpect(jsonPath("$.length()").value(0));
    }

    private Long productWithStock(String sku, String price, int stock) throws Exception {
        String product = this.mvc.perform(post("/api/inventory/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"%s\",\"name\":\"Product %s\",\"price\":%s}".formatted(sku, sku, price)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long id = ((Number) JsonPath.read(product, "$.id")).longValue();
        this.mvc.perform(post("/api/inventory/products/" + id + "/stock-entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":%d}".formatted(stock)))
                .andExpect(status().isOk());
        return id;
    }

    private Integer stockOf(Long productId) throws Exception {
        String product = this.mvc.perform(get("/api/inventory/products/" + productId))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(product, "$.stock");
    }

    private static MockHttpServletRequestBuilder placeOrder(String itemsJson) {
        return post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"items\":%s}".formatted(itemsJson));
    }
}
