package edu.bo.uyunidev.sale.project.modulith.inventory.dto;

import java.math.BigDecimal;

public record ProductDto(Long id, String sku, String name, BigDecimal price, Integer stock) {
}
