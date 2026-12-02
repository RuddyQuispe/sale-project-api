package edu.bo.uyunidev.sale.project.modulith.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderDto(Long id, LocalDateTime createdAt, BigDecimal total, List<OrderDetailDto> details) {
}
