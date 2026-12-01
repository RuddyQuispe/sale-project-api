package edu.bo.uyunidev.sale.project.modulith.inventory.mapper;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import edu.bo.uyunidev.sale.project.modulith.inventory.dto.ProductDto;
import edu.bo.uyunidev.sale.project.modulith.inventory.entity.ProductEntity;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface InventoryMapper {

    ProductDto toProductDto(ProductEntity product);

    List<ProductDto> toProductDtos(List<ProductEntity> products);
}
