package edu.bo.uyunidev.sale.project.modulith.inventory.event;

import java.util.List;

/**
 * Asks inventory to reduce the stock of every item or none. Handled synchronously inside the publisher's transaction: a missing
 * product or stock throws, which rolls back the publisher's work too.
 *
 * @param reference identifier of the requester's record, echoed back in {@link StockReduced}
 */
public record ReduceStock(Long reference, List<StockItem> items) {
}
