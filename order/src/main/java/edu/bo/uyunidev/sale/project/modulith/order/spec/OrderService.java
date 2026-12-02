package edu.bo.uyunidev.sale.project.modulith.order.spec;

import java.util.List;

import edu.bo.uyunidev.sale.project.modulith.order.dto.CreateOrderRequest;
import edu.bo.uyunidev.sale.project.modulith.order.dto.OrderDto;
import edu.bo.uyunidev.sale.project.modulith.order.exception.OrderNotFoundException;
import edu.bo.uyunidev.sale.project.modulith.inventory.exception.InsufficientStockException;
import edu.bo.uyunidev.sale.project.modulith.inventory.exception.ProductNotFoundException;

/** Orders of n products that take their units from the warehouse stock. */
public interface OrderService {

    /**
     * Stores the order and takes its units from the warehouse in one transaction: all lines or none.
     *
     * @throws ProductNotFoundException if a product does not exist
     * @throws InsufficientStockException if a product lacks stock
     */
    OrderDto create(CreateOrderRequest request);

    /** Every order with its lines, in creation order. */
    List<OrderDto> findAll();

    /** @throws OrderNotFoundException if the order does not exist */
    OrderDto findById(Long id);
}
