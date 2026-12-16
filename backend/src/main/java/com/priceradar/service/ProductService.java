package com.priceradar.service;

import com.priceradar.dto.PageResponse;
import com.priceradar.dto.ProductDtos.*;
import com.priceradar.entity.MonitoringStatus;
import com.priceradar.entity.PriceHistory;
import com.priceradar.entity.Product;
import com.priceradar.entity.User;
import com.priceradar.exception.ApiException;
import com.priceradar.exception.BadRequestException;
import com.priceradar.exception.ConflictException;
import com.priceradar.exception.NotFoundException;
import com.priceradar.mapper.ProductMapper;
import com.priceradar.repository.PriceHistoryRepository;
import com.priceradar.repository.ProductRepository;
import com.priceradar.repository.UserRepository;
import com.priceradar.scraper.ScrapedProduct;
import com.priceradar.scraper.ScrapingEngine;
import com.priceradar.scraper.ScrapingEngine.ScrapeResult;
import com.priceradar.scraper.ScrapingException;
import com.priceradar.scraper.UrlSafetyValidator;
import com.priceradar.util.Sanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.List;

import static com.priceradar.repository.ProductSpecifications.*;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;
    private final PriceHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final ScrapingEngine scrapingEngine;
    private final UrlSafetyValidator urlValidator;
    private final ScrapingLogService scrapingLogService;
    private final PriceStatisticsService statisticsService;
    private final NotificationQueryService notificationsReader;
    private final TransactionTemplate tx;

    public ProductService(ProductRepository productRepository,
                          PriceHistoryRepository historyRepository,
                          UserRepository userRepository,
                          ScrapingEngine scrapingEngine,
                          UrlSafetyValidator urlValidator,
                          ScrapingLogService scrapingLogService,
                          PriceStatisticsService statisticsService,
                          NotificationQueryService notificationsReader,
                          PlatformTransactionManager transactionManager) {
        this.productRepository = productRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.scrapingEngine = scrapingEngine;
        this.urlValidator = urlValidator;
        this.scrapingLogService = scrapingLogService;
        this.statisticsService = statisticsService;
        this.notificationsReader = notificationsReader;
        this.tx = new TransactionTemplate(transactionManager);
    }

    public record ProductFilter(String store, MonitoringStatus status, BigDecimal minPrice, BigDecimal maxPrice,
                                Boolean onlyDrops, Boolean withFailures, String search) {
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductSummaryResponse> list(Long userId, ProductFilter f, Pageable pageable) {
        if (f.minPrice() != null && f.maxPrice() != null && f.minPrice().compareTo(f.maxPrice()) > 0) {
            throw new BadRequestException("O preço mínimo não pode ser maior que o máximo");
        }
        Specification<Product> spec = Specification.where(ownedBy(userId))
                .and(store(f.store()))
                .and(status(f.status()))
                .and(minPrice(f.minPrice()))
                .and(maxPrice(f.maxPrice()))
                .and(onlyDrops(f.onlyDrops()))
                .and(withFailures(f.withFailures()))
                .and(search(f.search()));
        Page<Product> page = productRepository.findAll(spec, pageable);
        return PageResponse.of(page, p -> ProductMapper.toSummary(p, statisticsService.sparkline(p.getId())));
    }

    @Transactional(readOnly = true)
    public List<String> stores(Long userId) {
        return productRepository.findDistinctStoresByUserId(userId);
    }

    @Transactional(readOnly = true)
    public ProductDetailResponse detail(Long userId, Long productId) {
        Product product = owned(userId, productId);
        return ProductMapper.toDetail(product, statisticsService.statistics(product),
                notificationsReader.forProduct(productId));
    }

    @Transactional(readOnly = true)
    public List<PricePointResponse> history(Long userId, Long productId, Integer days) {
        owned(userId, productId);
        if (days != null && (days < 1 || days > 3650)) {
            throw new BadRequestException("O período deve estar entre 1 e 3650 dias");
        }
        return statisticsService.history(productId, days);
    }

    /**
     * Cadastra um produto: valida a URL, coleta os dados da página e grava o produto
     * com o primeiro registro de histórico. A coleta acontece fora da transação.
     */
    public ProductDetailResponse create(Long userId, CreateProductRequest request) {
        String url = normalizeUrl(request.url());
        if (productRepository.existsByUserIdAndUrl(userId, url)) {
            throw new ConflictException("Este produto já está sendo monitorado");
        }

        ScrapeResult result;
        long start = System.nanoTime();
        try {
            result = scrapingEngine.scrape(url);
        } catch (ScrapingException e) {
            scrapingLogService.failure(null, null, url, (System.nanoTime() - start) / 1_000_000, 1, e.getMessage());
            HttpStatus status = switch (e.getReason()) {
                case INVALID_URL, BLOCKED_BY_POLICY -> HttpStatus.BAD_REQUEST;
                default -> HttpStatus.UNPROCESSABLE_ENTITY;
            };
            throw new ApiException(status, "Não foi possível coletar o produto: " + e.getMessage());
        }

        Long productId = tx.execute(status -> {
            User user = userRepository.getReferenceById(userId);
            ScrapedProduct data = result.product();
            Product product = new Product();
            product.setUser(user);
            product.setUrl(url);
            product.setName(data.name());
            product.setImageUrl(data.imageUrl());
            product.setStore(data.store());
            product.setCurrency(data.currency());
            product.setCurrentPrice(data.price());
            product.setTargetPrice(request.targetPrice());
            product.setAvailability(data.availability());
            product.setMonitoringStatus(MonitoringStatus.ACTIVE);
            product.setLastCheckedAt(Instant.now());
            productRepository.save(product);
            historyRepository.save(new PriceHistory(product, data.price(), data.availability(), data.collectedAt()));
            scrapingLogService.success(product.getId(), null, url, result.durationMs(), result.attempts(), data.strategy());
            return product.getId();
        });
        log.info("Produto cadastrado id={} loja={} estratégia={}", productId, result.product().store(),
                result.product().strategy());
        return tx.execute(status -> detail(userId, productId));
    }

    @Transactional
    public ProductDetailResponse update(Long userId, Long productId, UpdateProductRequest request) {
        Product product = owned(userId, productId);
        product.setName(Sanitizer.plainText(request.name(), 500));
        boolean targetChanged = request.targetPrice() == null
                ? product.getTargetPrice() != null
                : product.getTargetPrice() == null || request.targetPrice().compareTo(product.getTargetPrice()) != 0;
        product.setTargetPrice(request.targetPrice());
        if (targetChanged) {
            product.setTargetAlertArmed(true); // novo alvo: volta a poder notificar
        }
        productRepository.flush();
        return detail(userId, productId);
    }

    @Transactional
    public void delete(Long userId, Long productId) {
        productRepository.delete(owned(userId, productId));
    }

    @Transactional
    public ProductSummaryResponse setStatus(Long userId, Long productId, MonitoringStatus status) {
        Product product = owned(userId, productId);
        product.setMonitoringStatus(status);
        if (status == MonitoringStatus.ACTIVE) {
            product.setConsecutiveFailures(0);
        }
        return ProductMapper.toSummary(product, statisticsService.sparkline(productId));
    }

    @Transactional(readOnly = true)
    public ProductSummaryResponse summary(Long userId, Long productId) {
        Product product = owned(userId, productId);
        return ProductMapper.toSummary(product, statisticsService.sparkline(productId));
    }

    /** Garante que o produto existe e pertence ao usuário (404 em ambos os casos, sem vazar existência). */
    public Product owned(Long userId, Long productId) {
        return productRepository.findByIdAndUserId(productId, userId)
                .orElseThrow(() -> new NotFoundException("Produto não encontrado"));
    }

    /** Valida a forma da URL e remove fragmentos (#...), que não mudam a página. */
    String normalizeUrl(String raw) {
        try {
            URI uri = urlValidator.parseAndCheckSyntax(raw);
            return new URI(uri.getScheme().toLowerCase(), uri.getAuthority(), uri.getPath(), uri.getQuery(), null)
                    .toString();
        } catch (ScrapingException e) {
            throw new BadRequestException(e.getMessage());
        } catch (URISyntaxException e) {
            throw new BadRequestException("URL malformada");
        }
    }
}
