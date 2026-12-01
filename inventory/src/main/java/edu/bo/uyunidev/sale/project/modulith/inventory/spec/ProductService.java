package edu.bo.uyunidev.sale.project.modulith.inventory.spec;

import java.util.List;

import edu.bo.uyunidev.sale.project.modulith.inventory.dto.CreateProductRequest;
import edu.bo.uyunidev.sale.project.modulith.inventory.dto.ProductDto;
import edu.bo.uyunidev.sale.project.modulith.inventory.exception.DuplicateSkuException;
import edu.bo.uyunidev.sale.project.modulith.inventory.exception.ProductNotFoundException;

/** Products of the single warehouse and their stock on hand. */
public interface ProductService {

    /**
     * Registers a product without stock. The SKU is stored trimmed and in upper case.
     *
     * @throws DuplicateSkuException if another product already has the SKU
     */
    ProductDto create(CreateProductRequest request);

    /** Every product, in registration order. */
    List<ProductDto> findAll();

    /** @throws ProductNotFoundException if the product does not exist */
    ProductDto findById(Long id);

    /**
     * Adds units received in the warehouse to the stock on hand.
     *
     * @throws ProductNotFoundException if the product does not exist
     */
    ProductDto addStock(Long id, Integer quantity);
}
