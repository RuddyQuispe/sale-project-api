package edu.bo.uyunidev.sale.project.modulith.inventory.event;

/** Units of one product to take from the warehouse. */
public record StockItem(Long productId, Integer quantity) {
}
