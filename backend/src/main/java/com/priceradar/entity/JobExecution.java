package com.priceradar.entity;

import jakarta.persistence.*;

import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "job_executions")
public class JobExecution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 20)
    private TriggerType triggerType = TriggerType.SCHEDULED;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "total_products", nullable = false)
    private int totalProducts;

    @Column(name = "successful_collections", nullable = false)
    private int successfulCollections;

    @Column(name = "failed_collections", nullable = false)
    private int failedCollections;

    @Column(name = "notifications_generated", nullable = false)
    private int notificationsGenerated;

    @Enumerated(EnumType.STRING)
    @Column(name = "execution_status", nullable = false, length = 30)
    private JobStatus executionStatus = JobStatus.RUNNING;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    public Long getDurationMs() {
        if (startedAt == null || finishedAt == null) {
            return null;
        }
        return Duration.between(startedAt, finishedAt).toMillis();
    }

    public Long getId() { return id; }
    public TriggerType getTriggerType() { return triggerType; }
    public void setTriggerType(TriggerType triggerType) { this.triggerType = triggerType; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
    public int getTotalProducts() { return totalProducts; }
    public void setTotalProducts(int totalProducts) { this.totalProducts = totalProducts; }
    public int getSuccessfulCollections() { return successfulCollections; }
    public void setSuccessfulCollections(int successfulCollections) { this.successfulCollections = successfulCollections; }
    public int getFailedCollections() { return failedCollections; }
    public void setFailedCollections(int failedCollections) { this.failedCollections = failedCollections; }
    public int getNotificationsGenerated() { return notificationsGenerated; }
    public void setNotificationsGenerated(int notificationsGenerated) { this.notificationsGenerated = notificationsGenerated; }
    public JobStatus getExecutionStatus() { return executionStatus; }
    public void setExecutionStatus(JobStatus executionStatus) { this.executionStatus = executionStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
