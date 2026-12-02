package edu.bo.uyunidev.sale.project.modulith.order.service;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import io.micrometer.observation.annotation.Observed;

import edu.bo.uyunidev.sale.project.modulith.order.entity.OrderDetailEntity;
import edu.bo.uyunidev.sale.project.modulith.order.entity.OrderEntity;
import edu.bo.uyunidev.sale.project.modulith.order.exception.OrderNotFoundException;
import edu.bo.uyunidev.sale.project.modulith.order.repository.OrderRepository;
import edu.bo.uyunidev.sale.project.modulith.inventory.event.ReducedItem;
import edu.bo.uyunidev.sale.project.modulith.inventory.event.StockReduced;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class StockReducedListener {

    private final OrderRepository orders;

    /** MANDATORY: runs inside the transaction of OrderService.create, where the order was just saved. */
    @EventListener
    @Observed(name = "module.event", contextualName = "order: StockReduced")
    @Transactional(propagation = Propagation.MANDATORY)
    public void on(StockReduced reduced) {
        OrderEntity order = this.orders.findById(reduced.reference()).orElseThrow(OrderNotFoundException::new);
        for (ReducedItem item : reduced.items()) {
            OrderDetailEntity detail = new OrderDetailEntity();
            detail.setOrder(order);
            detail.setProductId(item.productId());
            detail.setQuantity(item.quantity());
            detail.setUnitPrice(item.unitPrice());
            order.getDetails().add(detail);
        }
    }
}
