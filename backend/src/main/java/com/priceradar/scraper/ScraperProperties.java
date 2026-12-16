package com.priceradar.scraper;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "priceradar.scraper")
public record ScraperProperties(
        String userAgent,
        int timeoutMs,
        int maxRetries,
        long retryBackoffMs,
        long minIntervalPerDomainMs,
        int maxBodySizeBytes,
        boolean respectRobotsTxt,
        /* Apenas para testes locais. Em produção deve permanecer false. */
        boolean allowPrivateNetworks,
        String mercadoLivreAccessToken
) {
    public ScraperProperties {
        if (userAgent == null || userAgent.isBlank()) {
            userAgent = "PriceRadarBot/1.0";
        }
        if (timeoutMs <= 0) timeoutMs = 10_000;
        if (maxRetries < 0) maxRetries = 0;
        if (maxRetries > 5) maxRetries = 5;
        if (retryBackoffMs < 0) retryBackoffMs = 1_000;
        if (minIntervalPerDomainMs < 0) minIntervalPerDomainMs = 0;
        if (maxBodySizeBytes <= 0) maxBodySizeBytes = 5 * 1024 * 1024;
    }
}
