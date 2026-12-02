package edu.bo.uyunidev.sale.project.modulith.inventory.event;

import java.math.BigDecimal;

/** Units of one product taken from the warehouse, with the product's price at that moment. */
public record ReducedItem(Long productId, Integer quantity, BigDecimal unitPrice) {
}
