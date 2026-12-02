package edu.bo.uyunidev.sale.project.modulith.inventory.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.bo.uyunidev.sale.project.modulith.inventory.dto.CreateProductRequest;
import edu.bo.uyunidev.sale.project.modulith.inventory.dto.ProductDto;
import edu.bo.uyunidev.sale.project.modulith.inventory.entity.ProductEntity;
import edu.bo.uyunidev.sale.project.modulith.inventory.exception.DuplicateSkuException;
import edu.bo.uyunidev.sale.project.modulith.inventory.exception.ProductNotFoundException;
import edu.bo.uyunidev.sale.project.modulith.inventory.mapper.InventoryMapper;
import edu.bo.uyunidev.sale.project.modulith.inventory.repository.ProductRepository;
import edu.bo.uyunidev.sale.project.modulith.inventory.spec.ProductService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class ProductServiceImpl implements ProductService {

    private final ProductRepository products;
    private final InventoryMapper mapper;

    @Override
    @Transactional
    public ProductDto create(CreateProductRequest request) {
        ProductEntity product = new ProductEntity();
        product.setSku(request.sku().strip().toUpperCase(Locale.ROOT));
        product.setName(request.name().strip());
        product.setPrice(request.price());
        product.setCreatedAt(LocalDateTime.now());
        try {
            // The UNIQUE constraint decides, so two simultaneous registrations of one SKU cannot both succeed
            return this.mapper.toProductDto(this.products.saveAndFlush(product));
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateSkuException();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductDto> findAll() {
        return this.mapper.toProductDtos(this.products.findAllByOrderByIdAsc());
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDto findById(Long id) {
        return this.products.findById(id).map(this.mapper::toProductDto).orElseThrow(ProductNotFoundException::new);
    }

    @Override
    @Transactional
    public ProductDto addStock(Long id, Integer quantity) {
        if (this.products.addStock(id, quantity) == 0) {
            throw new ProductNotFoundException();
        }
        return this.findById(id);
    }
}
