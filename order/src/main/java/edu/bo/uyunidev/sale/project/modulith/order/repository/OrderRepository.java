package edu.bo.uyunidev.sale.project.modulith.order.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import edu.bo.uyunidev.sale.project.modulith.order.entity.OrderEntity;

public interface OrderRepository extends JpaRepository<OrderEntity, Long> {

    /** Details fetched in the same query, so listing n orders is not n + 1 queries. */
    @EntityGraph(attributePaths = "details")
    List<OrderEntity> findAllByOrderByIdAsc();

    @Override
    @EntityGraph(attributePaths = "details")
    Optional<OrderEntity> findById(Long id);
}
