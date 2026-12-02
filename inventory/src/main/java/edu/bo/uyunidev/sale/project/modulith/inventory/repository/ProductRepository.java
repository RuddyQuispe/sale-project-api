package edu.bo.uyunidev.sale.project.modulith.inventory.repository;

import java.util.Collection;
import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.bo.uyunidev.sale.project.modulith.inventory.entity.ProductEntity;

public interface ProductRepository extends JpaRepository<ProductEntity, Long> {

    List<ProductEntity> findAllByOrderByIdAsc();

    /** SELECT ... FOR UPDATE: the rows stay locked until the transaction ends. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<ProductEntity> findAllByIdInOrderByIdAsc(Collection<Long> ids);

    /** Single atomic UPDATE, so simultaneous entries for one product never overwrite each other. Returns the rows updated. */
    @Modifying(clearAutomatically = true)
    @Query("update ProductEntity p set p.stock = p.stock + :quantity where p.id = :id")
    int addStock(@Param("id") Long id, @Param("quantity") Integer quantity);
}
