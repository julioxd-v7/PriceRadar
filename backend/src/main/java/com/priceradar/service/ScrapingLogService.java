package com.priceradar.service;

import com.priceradar.entity.ScrapingLog;
import com.priceradar.entity.ScrapingStatus;
import com.priceradar.repository.ScrapingLogRepository;
import com.priceradar.util.Sanitizer;
import org.springframework.stereotype.Service;

/** Registra cada tentativa de coleta (sucesso ou falha) em scraping_logs. */
@Service
public class ScrapingLogService {

    private final ScrapingLogRepository repository;

    public ScrapingLogService(ScrapingLogRepository repository) {
        this.repository = repository;
    }

    public void success(Long productId, Long jobId, String url, long durationMs, int attempts, String strategy) {
        save(productId, jobId, url, ScrapingStatus.SUCCESS, durationMs, attempts, strategy, null);
    }

    public void failure(Long productId, Long jobId, String url, long durationMs, int attempts, String error) {
        save(productId, jobId, url, ScrapingStatus.FAILED, durationMs, attempts, null, error);
    }

    private void save(Long productId, Long jobId, String url, ScrapingStatus status, long durationMs,
                      int attempts, String strategy, String error) {
        ScrapingLog log = new ScrapingLog();
        log.setProductId(productId);
        log.setJobExecutionId(jobId);
        log.setUrl(Sanitizer.truncate(url, 2048));
        log.setExecutionStatus(status);
        log.setExecutionDuration(Math.max(0, durationMs));
        log.setAttempts(Math.max(1, attempts));
        log.setStrategy(Sanitizer.truncate(strategy, 60));
        log.setErrorMessage(Sanitizer.truncate(error, 1000));
        repository.save(log);
    }
}
