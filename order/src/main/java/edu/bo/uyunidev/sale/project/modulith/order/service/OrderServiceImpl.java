package edu.bo.uyunidev.sale.project.modulith.order.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.bo.uyunidev.sale.project.modulith.order.dto.CreateOrderRequest;
import edu.bo.uyunidev.sale.project.modulith.order.dto.OrderDto;
import edu.bo.uyunidev.sale.project.modulith.order.entity.OrderEntity;
import edu.bo.uyunidev.sale.project.modulith.order.exception.OrderNotFoundException;
import edu.bo.uyunidev.sale.project.modulith.order.mapper.OrderMapper;
import edu.bo.uyunidev.sale.project.modulith.order.repository.OrderRepository;
import edu.bo.uyunidev.sale.project.modulith.order.spec.OrderService;
import edu.bo.uyunidev.sale.project.modulith.inventory.event.StockItem;
import edu.bo.uyunidev.sale.project.modulith.inventory.event.ReduceStock;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class OrderServiceImpl implements OrderService {

    private final OrderRepository orders;
    private final OrderMapper mapper;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional
    public OrderDto create(CreateOrderRequest request) {
        OrderEntity order = new OrderEntity();
        order.setCreatedAt(LocalDateTime.now());
        this.orders.save(order);

        // Inventory handles it synchronously in this transaction and answers with StockReduced, which adds the lines;
        // a missing product or stock throws and rolls back the order
        List<StockItem> items = request.items().stream()
                .map(item -> new StockItem(item.productId(), item.quantity()))
                .toList();
        this.events.publishEvent(new ReduceStock(order.getId(), items));
        return this.mapper.toOrderDto(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderDto> findAll() {
        return this.mapper.toOrderDtos(this.orders.findAllByOrderByIdAsc());
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDto findById(Long id) {
        return this.orders.findById(id).map(this.mapper::toOrderDto).orElseThrow(OrderNotFoundException::new);
    }
}
