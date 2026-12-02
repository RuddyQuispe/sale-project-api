package edu.bo.uyunidev.sale.project.modulith.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Units received in the warehouse. The upper bound keeps a single entry far from overflowing the INT stock column. */
public record StockEntryRequest(@NotNull @Min(1) @Max(1_000_000) Integer quantity) {
}
