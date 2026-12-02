package edu.bo.uyunidev.sale.project.modulith.order.controller;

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

import edu.bo.uyunidev.sale.project.modulith.order.dto.CreateOrderRequest;
import edu.bo.uyunidev.sale.project.modulith.order.dto.OrderDto;
import edu.bo.uyunidev.sale.project.modulith.order.spec.OrderService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
class OrderController {

    private final OrderService orderService;

    @PostMapping
    ResponseEntity<OrderDto> create(@Valid @RequestBody CreateOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(this.orderService.create(request));
    }

    @GetMapping
    ResponseEntity<List<OrderDto>> findAll() {
        return ResponseEntity.ok(this.orderService.findAll());
    }

    @GetMapping("/{id}")
    ResponseEntity<OrderDto> findById(@PathVariable Long id) {
        return ResponseEntity.ok(this.orderService.findById(id));
    }
}
