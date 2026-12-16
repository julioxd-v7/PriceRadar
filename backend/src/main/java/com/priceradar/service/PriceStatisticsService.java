package com.priceradar.service;

import com.priceradar.dto.ProductDtos.PricePointResponse;
import com.priceradar.dto.ProductDtos.PriceStatistics;
import com.priceradar.entity.PriceHistory;
import com.priceradar.entity.Product;
import com.priceradar.mapper.ProductMapper;
import com.priceradar.repository.PriceHistoryRepository;
import com.priceradar.repository.PriceHistoryRepository.PriceStatsView;
import com.priceradar.util.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Service
public class PriceStatisticsService {

    private final PriceHistoryRepository historyRepository;

    public PriceStatisticsService(PriceHistoryRepository historyRepository) {
        this.historyRepository = historyRepository;
    }

    @Transactional(readOnly = true)
    public PriceStatistics statistics(Product product) {
        PriceStatsView view = historyRepository.statsFor(product.getId());
        BigDecimal initial = historyRepository
                .findFirstByProductIdAndPriceIsNotNullOrderByCollectedAtAscIdAsc(product.getId())
                .map(PriceHistory::getPrice).orElse(null);
        BigDecimal avg = view == null || view.getAvgPrice() == null
                ? null : Money.scale(BigDecimal.valueOf(view.getAvgPrice()));
        BigDecimal current = product.getCurrentPrice();
        return new PriceStatistics(
                current,
                initial,
                view == null ? null : Money.scale(view.getMinPrice()),
                view == null ? null : Money.scale(view.getMaxPrice()),
                avg,
                Money.dropPercent(initial, current),
                Money.variationPercent(product.getPreviousPrice(), current),
                view == null || view.getSamples() == null ? 0 : view.getSamples(),
                product.getLastCheckedAt());
    }

    @Transactional(readOnly = true)
    public List<PricePointResponse> history(Long productId, Integer days) {
        List<PriceHistory> rows = days == null
                ? historyRepository.findByProductIdOrderByCollectedAtAsc(productId)
                : historyRepository.findByProductIdAndCollectedAtGreaterThanEqualOrderByCollectedAtAsc(
                productId, Instant.now().minus(days, ChronoUnit.DAYS));
        return rows.stream().map(ProductMapper::toPoint).toList();
    }

    /** Até 30 preços válidos mais recentes, em ordem cronológica, para o mini-gráfico. */
    @Transactional(readOnly = true)
    public List<BigDecimal> sparkline(Long productId) {
        List<BigDecimal> prices = new ArrayList<>(historyRepository.findTop30ByProductIdOrderByCollectedAtDesc(productId)
                .stream().map(PriceHistory::getPrice).filter(Objects::nonNull).toList());
        Collections.reverse(prices);
        return prices;
    }
}
