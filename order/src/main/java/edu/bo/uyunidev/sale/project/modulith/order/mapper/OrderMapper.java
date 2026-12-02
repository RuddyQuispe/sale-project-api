package edu.bo.uyunidev.sale.project.modulith.order.mapper;

import java.math.BigDecimal;
import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import edu.bo.uyunidev.sale.project.modulith.order.dto.OrderDto;
import edu.bo.uyunidev.sale.project.modulith.order.entity.OrderDetailEntity;
import edu.bo.uyunidev.sale.project.modulith.order.entity.OrderEntity;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface OrderMapper {

    @Mapping(target = "total", expression = "java(this.totalOf(order.getDetails()))")
    OrderDto toOrderDto(OrderEntity order);

    List<OrderDto> toOrderDtos(List<OrderEntity> orders);

    /** Not stored: it is always the sum of the lines. */
    default BigDecimal totalOf(List<OrderDetailEntity> details) {
        return details.stream()
                .map(detail -> detail.getUnitPrice().multiply(BigDecimal.valueOf(detail.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
