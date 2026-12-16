package com.priceradar.scraper;

import com.priceradar.entity.Availability;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Dados extraídos e validados de uma página de produto.
 * {@code price} pode ser nulo somente quando o produto está indisponível.
 */
public record ScrapedProduct(
        String name,
        String imageUrl,
        BigDecimal price,
        String currency,
        Availability availability,
        String store,
        String url,
        Instant collectedAt,
        String strategy
) {
}
