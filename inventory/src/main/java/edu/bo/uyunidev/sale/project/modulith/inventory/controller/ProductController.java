package edu.bo.uyunidev.sale.project.modulith.inventory.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import edu.bo.uyunidev.sale.project.modulith.inventory.dto.CreateProductRequest;
import edu.bo.uyunidev.sale.project.modulith.inventory.dto.ProductDto;
import edu.bo.uyunidev.sale.project.modulith.inventory.dto.StockEntryRequest;
import edu.bo.uyunidev.sale.project.modulith.inventory.spec.ProductService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/inventory/products")
@RequiredArgsConstructor
class ProductController {

    private final ProductService productService;

    @PostMapping
    ResponseEntity<ProductDto> create(@Valid @RequestBody CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(this.productService.create(request));
    }

    @GetMapping
    ResponseEntity<List<ProductDto>> findAll() {
        return ResponseEntity.ok(this.productService.findAll());
    }

    @GetMapping("/{id}")
    ResponseEntity<ProductDto> findById(@PathVariable Long id) {
        return ResponseEntity.ok(this.productService.findById(id));
    }

    @PostMapping("/{id}/stock-entries")
    ResponseEntity<ProductDto> addStock(@PathVariable Long id, @Valid @RequestBody StockEntryRequest request) {
        return ResponseEntity.ok(this.productService.addStock(id, request.quantity()));
    }
}
