package com.priceradar.repository;

import com.priceradar.entity.PriceHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PriceHistoryRepository extends JpaRepository<PriceHistory, Long> {

    /** Último preço válido (não nulo) registrado para o produto. */
    Optional<PriceHistory> findFirstByProductIdAndPriceIsNotNullOrderByCollectedAtDescIdDesc(Long productId);

    /** Primeiro preço válido registrado (preço inicial). */
    Optional<PriceHistory> findFirstByProductIdAndPriceIsNotNullOrderByCollectedAtAscIdAsc(Long productId);

    List<PriceHistory> findByProductIdOrderByCollectedAtAsc(Long productId);

    List<PriceHistory> findByProductIdAndCollectedAtGreaterThanEqualOrderByCollectedAtAsc(Long productId, Instant from);

    List<PriceHistory> findTop30ByProductIdOrderByCollectedAtDesc(Long productId);

    @Query("""
            select min(h.price) as minPrice, max(h.price) as maxPrice,
                   avg(h.price) as avgPrice, count(h) as samples
            from PriceHistory h
            where h.product.id = :productId and h.price is not null
            """)
    PriceStatsView statsFor(@Param("productId") Long productId);

    interface PriceStatsView {
        BigDecimal getMinPrice();
        BigDecimal getMaxPrice();
        Double getAvgPrice();
        Long getSamples();
    }
}
