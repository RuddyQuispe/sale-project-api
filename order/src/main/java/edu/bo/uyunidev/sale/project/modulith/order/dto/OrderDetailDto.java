package edu.bo.uyunidev.sale.project.modulith.order.dto;

import java.math.BigDecimal;

public record OrderDetailDto(Long productId, Integer quantity, BigDecimal unitPrice) {
}
