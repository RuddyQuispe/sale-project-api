package edu.bo.uyunidev.sale.project.modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import edu.bo.uyunidev.sale.project.modulith.inventory.exception.InsufficientStockException;
import edu.bo.uyunidev.sale.project.modulith.order.dto.CreateOrderRequest;
import edu.bo.uyunidev.sale.project.modulith.order.dto.OrderDto;
import edu.bo.uyunidev.sale.project.modulith.order.dto.OrderItemRequest;
import edu.bo.uyunidev.sale.project.modulith.order.spec.OrderService;
import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;

/** The events between modules are handled in memory, so each listener records its own observation (a span). */
@SpringBootTest
@ActiveProfiles("dev")
@Import({ TestcontainersConfiguration.class, EventTracingTests.Registry.class })
class EventTracingTests {

    @TestConfiguration
    static class Registry {

        @Bean
        TestObservationRegistry observationRegistry() {
            return TestObservationRegistry.create();
        }
    }

    @Autowired
    private TestObservationRegistry registry;
    @Autowired
    private OrderService orderService;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void creatingAnOrderObservesTheStockEventsOfBothModules() {
        Long productId = this.productWithStock(5);

        OrderDto order = this.orderService.create(new CreateOrderRequest(List.of(new OrderItemRequest(productId, 2))));

        TestObservationRegistryAssert.assertThat(this.registry)
                .hasAnObservation(observation -> observation.hasNameEqualTo("module.event")
                        .hasContextualNameEqualTo("inventory: ReduceStock"))
                .hasAnObservation(observation -> observation.hasNameEqualTo("module.event")
                        .hasContextualNameEqualTo("order: StockReduced"));
        assertThat(this.stockOf(productId)).isEqualTo(3);
        assertThat(this.detailsOf(order.id())).isEqualTo(1);
    }

    /** The observation wraps the listener but must not swallow its exception: the order is rolled back as before. */
    @Test
    void aRejectedStockReductionStillRollsBackTheOrder() {
        Long productId = this.productWithStock(1);
        Integer ordersBefore = this.jdbc.queryForObject("SELECT count(*) FROM orders", Integer.class);

        assertThatThrownBy(() -> this.orderService.create(new CreateOrderRequest(List.of(new OrderItemRequest(productId, 2)))))
                .isInstanceOf(InsufficientStockException.class);

        assertThat(this.jdbc.queryForObject("SELECT count(*) FROM orders", Integer.class)).isEqualTo(ordersBefore);
        assertThat(this.stockOf(productId)).isEqualTo(1);
        TestObservationRegistryAssert.assertThat(this.registry)
                .hasAnObservation(observation -> observation.hasContextualNameEqualTo("inventory: ReduceStock").assertThatError()
                        .isInstanceOf(InsufficientStockException.class));
    }

    /** A unique SKU per call, so reruns against the same database never collide. */
    private Long productWithStock(int stock) {
        return this.jdbc.queryForObject("""
                INSERT INTO products (sku, name, price, stock, created_at)
                VALUES (?, 'Traced coffee', 10.50, ?, now()) RETURNING id""", Long.class,
                "EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(), stock);
    }

    private Integer stockOf(Long productId) {
        return this.jdbc.queryForObject("SELECT stock FROM products WHERE id = ?", Integer.class, productId);
    }

    private Integer detailsOf(Long orderId) {
        return this.jdbc.queryForObject("SELECT count(*) FROM order_detail WHERE order_id = ?", Integer.class, orderId);
    }
}
