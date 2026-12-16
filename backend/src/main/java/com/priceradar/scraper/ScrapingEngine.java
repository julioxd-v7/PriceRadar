package com.priceradar.scraper;

import com.priceradar.entity.Availability;
import com.priceradar.scraper.ScrapingException.Reason;
import com.priceradar.scraper.strategy.OfficialApiSource;
import com.priceradar.scraper.strategy.PartialProduct;
import com.priceradar.scraper.strategy.ScraperStrategy;
import com.priceradar.util.PriceParser;
import com.priceradar.util.Sanitizer;
import org.jsoup.nodes.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Orquestra a coleta de um produto:
 * <ol>
 *   <li>Valida a URL (anti-SSRF);</li>
 *   <li>Usa a API oficial da loja quando disponível;</li>
 *   <li>Caso contrário, baixa o HTML e aplica as estratégias em ordem de prioridade,
 *       completando campos ausentes com as estratégias seguintes;</li>
 *   <li>Valida e normaliza os dados antes de devolvê-los.</li>
 * </ol>
 */
@Service
public class ScrapingEngine {

    private static final Logger log = LoggerFactory.getLogger(ScrapingEngine.class);

    private final UrlSafetyValidator urlValidator;
    private final PageFetcher fetcher;
    private final List<ScraperStrategy> strategies;
    private final List<OfficialApiSource> apiSources;

    public ScrapingEngine(UrlSafetyValidator urlValidator, PageFetcher fetcher,
                          List<ScraperStrategy> strategies, List<OfficialApiSource> apiSources) {
        this.urlValidator = urlValidator;
        this.fetcher = fetcher;
        this.strategies = strategies.stream()
                .sorted(Comparator.comparingInt(ScraperStrategy::priority).reversed())
                .toList();
        this.apiSources = apiSources;
    }

    public ScrapeResult scrape(String rawUrl) {
        long start = System.nanoTime();
        URI uri = urlValidator.validate(rawUrl);

        for (OfficialApiSource api : apiSources) {
            if (api.isEnabled() && api.supports(uri)) {
                try {
                    ScrapedProduct fromApi = api.fetch(uri);
                    ScrapedProduct validated = validate(
                            new PartialProduct(fromApi.name(), fromApi.imageUrl(), fromApi.price(),
                                    fromApi.currency(), fromApi.availability(), fromApi.store()),
                            uri, api.name());
                    return new ScrapeResult(validated, 1, elapsedMs(start));
                } catch (ScrapingException e) {
                    log.warn("API oficial {} falhou para {}: {}. Usando coleta HTML.", api.name(), uri.getHost(), e.getMessage());
                }
            }
        }

        PageFetcher.FetchResult page = fetcher.fetch(uri);
        Document doc = page.document();
        URI finalUri = page.finalUri();

        PartialProduct merged = PartialProduct.EMPTY;
        String priceStrategy = null;
        for (ScraperStrategy strategy : strategies) {
            if (!strategy.supports(finalUri)) {
                continue;
            }
            try {
                PartialProduct found = strategy.extract(doc, finalUri);
                if (found == null || found.isEmpty()) {
                    continue;
                }
                if (merged.price() == null && found.price() != null) {
                    priceStrategy = strategy.name();
                }
                merged = merged.fillMissingFrom(found);
                if (merged.isComplete()) {
                    break;
                }
            } catch (RuntimeException e) {
                log.debug("Estratégia {} falhou em {}: {}", strategy.name(), finalUri.getHost(), e.toString());
            }
        }
        if (merged.name() == null && doc.title() != null && !doc.title().isBlank()) {
            merged = merged.fillMissingFrom(new PartialProduct(doc.title(), null, null, null, null, null));
        }
        ScrapedProduct product = validate(merged, finalUri, priceStrategy != null ? priceStrategy : "html");
        return new ScrapeResult(product, page.attempts(), elapsedMs(start));
    }

    /** Validação e normalização dos dados extraídos antes de serem armazenados. */
    ScrapedProduct validate(PartialProduct data, URI uri, String strategy) {
        String name = Sanitizer.plainText(data.name(), 500);
        if (name == null || name.isBlank()) {
            throw new ScrapingException(Reason.PARSE_ERROR,
                    "Nome do produto não encontrado. A estrutura da página pode ter mudado.", false);
        }

        Availability availability = data.availability() == null ? Availability.UNKNOWN : data.availability();
        BigDecimal price = data.price();
        if (price != null && (price.signum() <= 0 || price.compareTo(PriceParser.MAX_PRICE) > 0)) {
            price = null;
        }
        if (price == null && availability != Availability.OUT_OF_STOCK) {
            throw new ScrapingException(Reason.PARSE_ERROR,
                    "Preço não encontrado na página. A estrutura HTML da loja pode ter mudado.", false);
        }
        if (price != null && availability == Availability.UNKNOWN) {
            availability = Availability.IN_STOCK;
        }

        String currency = data.currency() == null ? "BRL" : data.currency().trim().toUpperCase(Locale.ROOT);
        if (!currency.matches("[A-Z]{3}")) {
            currency = "BRL";
        }

        String image = sanitizeImageUrl(data.imageUrl(), uri);
        String store = Sanitizer.plainText(StoreNameResolver.resolve(uri, data.store()), 120);

        return new ScrapedProduct(name, image, price, currency, availability, store, uri.toString(),
                Instant.now(), strategy);
    }

    private static String sanitizeImageUrl(String image, URI base) {
        if (image == null || image.isBlank()) {
            return null;
        }
        try {
            URI resolved = base.resolve(image.trim());
            String scheme = resolved.getScheme() == null ? "" : resolved.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("https") && !scheme.equals("http")) {
                return null;
            }
            String value = resolved.toString();
            return value.length() > 2048 ? null : value;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    public record ScrapeResult(ScrapedProduct product, int attempts, long durationMs) {
    }
}
