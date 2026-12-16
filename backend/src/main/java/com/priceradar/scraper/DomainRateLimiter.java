package com.priceradar.scraper;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Garante um intervalo mínimo entre requisições ao mesmo domínio,
 * para não sobrecarregar as lojas monitoradas.
 */
@Component
public class DomainRateLimiter {

    private final long minIntervalMs;
    private final ConcurrentHashMap<String, Object> locks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> lastRequestAt = new ConcurrentHashMap<>();

    public DomainRateLimiter(ScraperProperties properties) {
        this.minIntervalMs = properties.minIntervalPerDomainMs();
    }

    public void acquire(String host) {
        if (minIntervalMs <= 0 || host == null) {
            return;
        }
        String key = host.toLowerCase(Locale.ROOT);
        Object lock = locks.computeIfAbsent(key, k -> new Object());
        synchronized (lock) {
            long now = System.currentTimeMillis();
            long last = lastRequestAt.getOrDefault(key, 0L);
            long wait = last + minIntervalMs - now;
            if (wait > 0) {
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ScrapingException(ScrapingException.Reason.CONNECTION_ERROR, "Coleta interrompida", false, e);
                }
            }
            lastRequestAt.put(key, System.currentTimeMillis());
        }
    }
}
