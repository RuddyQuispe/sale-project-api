package edu.bo.uyunidev.sale.project.modulith.order.dto;

import java.util.List;
import java.util.Objects;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateOrderRequest(
        @NotNull @Size(min = 1, max = 50) List<@NotNull @Valid OrderItemRequest> items) {

    /** One line per product: a repeated product would be checked against the stock line by line, not in total. */
    @AssertTrue(message = "each product must appear only once")
    public boolean isWithoutRepeatedProducts() {
        if (this.items == null) {
            return true;
        }
        List<Long> productIds = this.items.stream().filter(Objects::nonNull).map(OrderItemRequest::productId)
                .filter(Objects::nonNull).toList();
        return productIds.stream().distinct().count() == productIds.size();
    }
}
