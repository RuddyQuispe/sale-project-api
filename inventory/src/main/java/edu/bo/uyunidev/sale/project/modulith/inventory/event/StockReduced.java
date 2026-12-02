package edu.bo.uyunidev.sale.project.modulith.inventory.event;

import java.util.List;

/** Published in the same transaction once every item of a {@link ReduceStock} was taken from the warehouse. */
public record StockReduced(Long reference, List<ReducedItem> items) {
}
