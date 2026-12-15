package com.priceradar.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "scraping_logs")
public class ScrapingLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "job_execution_id")
    private Long jobExecutionId;

    @Column(length = 2048)
    private String url;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_status", nullable = false, length = 20)
    private ScrapingStatus executionStatus;

    /** Duração em milissegundos. */
    @Column(name = "execution_duration", nullable = false)
    private long executionDuration;

    @Column(nullable = false)
    private int attempts = 1;

    @Column(length = 60)
    private String strategy;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "executed_at", nullable = false)
    private Instant executedAt;

    @PrePersist
    void onCreate() {
        if (executedAt == null) {
            executedAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getJobExecutionId() { return jobExecutionId; }
    public void setJobExecutionId(Long jobExecutionId) { this.jobExecutionId = jobExecutionId; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public ScrapingStatus getExecutionStatus() { return executionStatus; }
    public void setExecutionStatus(ScrapingStatus executionStatus) { this.executionStatus = executionStatus; }
    public long getExecutionDuration() { return executionDuration; }
    public void setExecutionDuration(long executionDuration) { this.executionDuration = executionDuration; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public String getStrategy() { return strategy; }
    public void setStrategy(String strategy) { this.strategy = strategy; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }
}
