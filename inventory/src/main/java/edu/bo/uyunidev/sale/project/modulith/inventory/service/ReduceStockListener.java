package edu.bo.uyunidev.sale.project.modulith.inventory.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import io.micrometer.observation.annotation.Observed;

import edu.bo.uyunidev.sale.project.modulith.inventory.entity.ProductEntity;
import edu.bo.uyunidev.sale.project.modulith.inventory.event.ReducedItem;
import edu.bo.uyunidev.sale.project.modulith.inventory.event.StockItem;
import edu.bo.uyunidev.sale.project.modulith.inventory.event.ReduceStock;
import edu.bo.uyunidev.sale.project.modulith.inventory.event.StockReduced;
import edu.bo.uyunidev.sale.project.modulith.inventory.exception.InsufficientStockException;
import edu.bo.uyunidev.sale.project.modulith.inventory.exception.ProductNotFoundException;
import edu.bo.uyunidev.sale.project.modulith.inventory.repository.ProductRepository;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class ReduceStockListener {

    private final ProductRepository products;
    private final ApplicationEventPublisher events;

    /** MANDATORY: runs only inside the publisher's transaction, so a rejection also rolls back the publisher's work. */
    @EventListener
    @Observed(name = "module.event", contextualName = "inventory: ReduceStock")
    @Transactional(propagation = Propagation.MANDATORY)
    public void on(ReduceStock request) {
        // Rows locked in id order: two requests sharing products wait for each other instead of deadlocking
        List<Long> productIds = request.items().stream().map(StockItem::productId).toList();
        Map<Long, ProductEntity> lockedById = this.products.findAllByIdInOrderByIdAsc(productIds).stream()
                .collect(Collectors.toMap(ProductEntity::getId, Function.identity()));

        List<ReducedItem> reduced = new ArrayList<>();
        for (StockItem item : request.items()) {
            ProductEntity product = lockedById.get(item.productId());
            if (product == null) {
                throw new ProductNotFoundException();
            }
            if (product.getStock() < item.quantity()) {
                throw new InsufficientStockException(product.getId());
            }
            product.setStock(product.getStock() - item.quantity());
            reduced.add(new ReducedItem(product.getId(), item.quantity(), product.getPrice()));
        }
        this.events.publishEvent(new StockReduced(request.reference(), reduced));
    }
}
