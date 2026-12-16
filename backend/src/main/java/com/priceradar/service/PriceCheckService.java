package com.priceradar.service;

import com.priceradar.entity.PriceHistory;
import com.priceradar.entity.Product;
import com.priceradar.repository.PriceHistoryRepository;
import com.priceradar.repository.ProductRepository;
import com.priceradar.scraper.ScrapedProduct;
import com.priceradar.scraper.ScrapingEngine;
import com.priceradar.scraper.ScrapingEngine.ScrapeResult;
import com.priceradar.scraper.ScrapingException;
import com.priceradar.util.Sanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/**
 * Verifica um produto: coleta o preço (fora de transação, pois envolve rede),
 * compara com o último preço válido e persiste histórico, produto e log de coleta
 * numa única transação curta.
 */
@Service
public class PriceCheckService {

    private static final Logger log = LoggerFactory.getLogger(PriceCheckService.class);

    private final ProductRepository productRepository;
    private final PriceHistoryRepository historyRepository;
    private final ScrapingEngine scrapingEngine;
    private final ScrapingLogService scrapingLogService;
    private final TransactionTemplate tx;

    public PriceCheckService(ProductRepository productRepository,
                             PriceHistoryRepository historyRepository,
                             ScrapingEngine scrapingEngine,
                             ScrapingLogService scrapingLogService,
                             PlatformTransactionManager transactionManager) {
        this.productRepository = productRepository;
        this.historyRepository = historyRepository;
        this.scrapingEngine = scrapingEngine;
        this.scrapingLogService = scrapingLogService;
        this.tx = new TransactionTemplate(transactionManager);
    }

    /**
     * @param jobExecutionId execução do agendador que originou a verificação (nulo em verificações manuais)
     */
    public CheckOutcome check(Long productId, Long jobExecutionId) {
        Optional<String> url = productRepository.findById(productId).map(Product::getUrl);
        if (url.isEmpty()) {
            return CheckOutcome.failure(productId, "Produto não encontrado");
        }
        long start = System.nanoTime();
        try {
            ScrapeResult result = scrapingEngine.scrape(url.get());
            CheckOutcome outcome = tx.execute(status -> persistSuccess(productId, jobExecutionId, result));
            log.info("Coleta ok productId={} preço={} variação={} estratégia={} duraçãoMs={}",
                    productId, outcome.currentPrice(), outcome.change(), result.product().strategy(), result.durationMs());
            return outcome;
        } catch (ScrapingException e) {
            return registerFailure(productId, jobExecutionId, url.get(), start, e.getMessage());
        } catch (RuntimeException e) {
            log.error("Erro inesperado ao verificar productId={}", productId, e);
            return registerFailure(productId, jobExecutionId, url.get(), start,
                    "Erro inesperado: " + e.getClass().getSimpleName());
        }
    }

    private CheckOutcome persistSuccess(Long productId, Long jobId, ScrapeResult result) {
        Product product = productRepository.findByIdForUpdate(productId).orElse(null);
        if (product == null) {
            return CheckOutcome.failure(productId, "Produto removido durante a coleta");
        }
        ScrapedProduct data = result.product();
        BigDecimal previous = historyRepository
                .findFirstByProductIdAndPriceIsNotNullOrderByCollectedAtDescIdDesc(productId)
                .map(PriceHistory::getPrice)
                .orElse(null);

        PriceHistory history = historyRepository.save(
                new PriceHistory(product, data.price(), data.availability(), data.collectedAt()));

        if (data.price() != null) {
            product.setPreviousPrice(previous);
            product.setCurrentPrice(data.price());
            product.setCurrency(data.currency());
        }
        product.setAvailability(data.availability());
        if (product.getImageUrl() == null && data.imageUrl() != null) {
            product.setImageUrl(data.imageUrl());
        }
        product.setLastCheckedAt(Instant.now());
        product.setConsecutiveFailures(0);
        product.setLastError(null);

        scrapingLogService.success(productId, jobId, product.getUrl(), result.durationMs(), result.attempts(),
                data.strategy());

        return new CheckOutcome(productId, true, previous, data.price(), history.getId(),
                CheckOutcome.compare(previous, data.price()), null, 0);
    }

    private CheckOutcome registerFailure(Long productId, Long jobId, String url, long startNanos, String message) {
        long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
        log.warn("Falha na coleta productId={} motivo=\"{}\"", productId, message);
        try {
            tx.executeWithoutResult(status -> {
                productRepository.findByIdForUpdate(productId).ifPresent(p -> {
                    p.setConsecutiveFailures(p.getConsecutiveFailures() + 1);
                    p.setLastError(Sanitizer.truncate(message, 1000));
                    p.setLastCheckedAt(Instant.now());
                });
                scrapingLogService.failure(productId, jobId, url, durationMs, 1, message);
            });
        } catch (RuntimeException e) {
            log.error("Não foi possível registrar a falha de coleta productId={}", productId, e);
        }
        return CheckOutcome.failure(productId, message);
    }
}
