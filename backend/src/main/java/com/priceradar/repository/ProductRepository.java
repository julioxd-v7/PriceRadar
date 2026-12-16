package com.priceradar.repository;

import com.priceradar.entity.MonitoringStatus;
import com.priceradar.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    Optional<Product> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndUrl(Long userId, String url);

    List<Product> findAllByUserId(Long userId);

    @Query("select p.id from Product p where p.monitoringStatus = :status order by p.id")
    List<Long> findIdsByMonitoringStatus(@Param("status") MonitoringStatus status);

    @Query("select distinct p.store from Product p where p.user.id = :userId order by p.store")
    List<String> findDistinctStoresByUserId(@Param("userId") Long userId);

    long countByConsecutiveFailuresGreaterThan(int failures);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    long countByUserId(Long userId);

    long countByUserIdAndMonitoringStatus(Long userId, MonitoringStatus status);

    long countByUserIdAndConsecutiveFailuresGreaterThan(Long userId, int failures);

    @Query("select count(p) from Product p where p.user.id = :userId and p.currentPrice < p.previousPrice")
    long countDropsByUserId(@Param("userId") Long userId);

    /** Economia potencial: soma de (preço inicial - preço atual) dos produtos que ficaram mais baratos. */
    @Query(value = """
            SELECT COALESCE(SUM(GREATEST(first_price.price - p.current_price, 0)), 0)
            FROM products p
            JOIN LATERAL (
                SELECT h.price FROM price_history h
                WHERE h.product_id = p.id AND h.price IS NOT NULL
                ORDER BY h.collected_at ASC, h.id ASC
                LIMIT 1
            ) first_price ON TRUE
            WHERE p.user_id = :userId AND p.current_price IS NOT NULL
            """, nativeQuery = true)
    java.math.BigDecimal potentialSavings(@Param("userId") Long userId);
}
