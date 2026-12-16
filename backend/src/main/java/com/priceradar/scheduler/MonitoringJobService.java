package com.priceradar.scheduler;

import com.priceradar.entity.JobExecution;
import com.priceradar.entity.JobStatus;
import com.priceradar.entity.MonitoringStatus;
import com.priceradar.entity.TriggerType;
import com.priceradar.notification.NotificationService;
import com.priceradar.repository.JobExecutionRepository;
import com.priceradar.repository.ProductRepository;
import com.priceradar.service.CheckOutcome;
import com.priceradar.service.ProductMonitorService;
import com.priceradar.util.Sanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Rotina de monitoramento de todos os produtos ativos.
 * <p>
 * Proteção contra execuções simultâneas em duas camadas:
 * <ol>
 *   <li>{@link AtomicBoolean} na instância;</li>
 *   <li>índice único parcial no banco (apenas um job_executions com status RUNNING),
 *       que vale também entre várias instâncias.</li>
 * </ol>
 * A falha na coleta de um produto é registrada e o processamento continua com os demais.
 */
@Service
public class MonitoringJobService {

    private static final Logger log = LoggerFactory.getLogger(MonitoringJobService.class);
    /** Uma execução RUNNING mais antiga que isso é considerada abandonada (ex.: queda do servidor). */
    private static final Duration STALE_AFTER = Duration.ofHours(6);

    private final ProductRepository productRepository;
    private final JobExecutionRepository jobRepository;
    private final ProductMonitorService monitorService;
    private final NotificationService notificationService;
    private final TransactionTemplate tx;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public MonitoringJobService(ProductRepository productRepository,
                                JobExecutionRepository jobRepository,
                                ProductMonitorService monitorService,
                                NotificationService notificationService,
                                PlatformTransactionManager transactionManager) {
        this.productRepository = productRepository;
        this.jobRepository = jobRepository;
        this.monitorService = monitorService;
        this.notificationService = notificationService;
        this.tx = new TransactionTemplate(transactionManager);
    }

    public boolean isRunning() {
        return running.get();
    }

    /** @return a execução registrada, ou vazio se outra execução já estava em andamento. */
    public Optional<JobExecution> run(TriggerType trigger) {
        if (!running.compareAndSet(false, true)) {
            recordSkipped(trigger, "Execução ignorada: a rotina já está em andamento nesta instância");
            return Optional.empty();
        }
        try {
            releaseStaleExecutions();
            Long jobId;
            try {
                jobId = tx.execute(status -> {
                    JobExecution job = new JobExecution();
                    job.setTriggerType(trigger);
                    job.setStartedAt(Instant.now());
                    job.setExecutionStatus(JobStatus.RUNNING);
                    return jobRepository.saveAndFlush(job).getId();
                });
            } catch (DataIntegrityViolationException alreadyRunning) {
                recordSkipped(trigger, "Execução ignorada: outra instância já está processando");
                return Optional.empty();
            }
            return Optional.of(process(jobId, trigger));
        } finally {
            running.set(false);
        }
    }

    private JobExecution process(Long jobId, TriggerType trigger) {
        MDC.put("jobId", String.valueOf(jobId));
        int success = 0;
        int failed = 0;
        int notifications = 0;
        JobStatus finalStatus;
        String error = null;
        try {
            List<Long> productIds = productRepository.findIdsByMonitoringStatus(MonitoringStatus.ACTIVE);
            log.info("Início da rotina de monitoramento trigger={} produtos={}", trigger, productIds.size());
            updateProgress(jobId, productIds.size(), 0, 0, 0);

            for (Long productId : productIds) {
                try {
                    CheckOutcome outcome = monitorService.monitor(productId, jobId);
                    if (outcome.success()) {
                        success++;
                        notifications += outcome.notificationsGenerated();
                    } else {
                        failed++;
                    }
                } catch (RuntimeException e) {
                    // Falha isolada: registra e segue para o próximo produto.
                    failed++;
                    log.error("Erro não tratado no produto {} durante a rotina", productId, e);
                }
                updateProgress(jobId, productIds.size(), success, failed, notifications);
            }

            int retried = notificationService.retryFailed();
            if (retried > 0) {
                log.info("Reenvio de {} notificações com falha", retried);
            }
            finalStatus = failed == 0 ? JobStatus.COMPLETED : JobStatus.COMPLETED_WITH_ERRORS;
        } catch (RuntimeException e) {
            log.error("A rotina de monitoramento falhou", e);
            finalStatus = JobStatus.FAILED;
            error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }

        final JobStatus status = finalStatus;
        final String errorMessage = error;
        final int s = success, f = failed, n = notifications;
        JobExecution finished = tx.execute(t -> {
            JobExecution job = jobRepository.findById(jobId).orElseThrow();
            job.setSuccessfulCollections(s);
            job.setFailedCollections(f);
            job.setNotificationsGenerated(n);
            job.setExecutionStatus(status);
            job.setErrorMessage(Sanitizer.truncate(errorMessage, 1000));
            job.setFinishedAt(Instant.now());
            return job;
        });
        log.info("Fim da rotina status={} sucesso={} falhas={} notificações={} duraçãoMs={}",
                status, s, f, n, finished == null ? null : finished.getDurationMs());
        MDC.remove("jobId");
        return finished;
    }

    /**
     * Libera a trava do banco deixada por execuções interrompidas (aplicação encerrada no meio).
     * Roda na inicialização e antes de cada execução.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void releaseStaleExecutions() {
        Instant limit = Instant.now().minus(STALE_AFTER);
        tx.executeWithoutResult(t -> jobRepository.findByExecutionStatusAndStartedAtBefore(JobStatus.RUNNING, limit)
                .forEach(job -> {
                    job.setExecutionStatus(JobStatus.FAILED);
                    job.setFinishedAt(Instant.now());
                    job.setErrorMessage("Execução interrompida (aplicação encerrada durante o processamento)");
                    log.warn("Execução {} marcada como interrompida", job.getId());
                }));
    }

    private void updateProgress(Long jobId, int total, int success, int failed, int notifications) {
        tx.executeWithoutResult(t -> jobRepository.findById(jobId).ifPresent(job -> {
            job.setTotalProducts(total);
            job.setSuccessfulCollections(success);
            job.setFailedCollections(failed);
            job.setNotificationsGenerated(notifications);
        }));
    }

    private void recordSkipped(TriggerType trigger, String reason) {
        log.warn(reason);
        try {
            tx.executeWithoutResult(t -> {
                JobExecution job = new JobExecution();
                job.setTriggerType(trigger);
                job.setStartedAt(Instant.now());
                job.setFinishedAt(Instant.now());
                job.setExecutionStatus(JobStatus.SKIPPED);
                job.setErrorMessage(reason);
                jobRepository.save(job);
            });
        } catch (RuntimeException e) {
            log.error("Não foi possível registrar execução ignorada", e);
        }
    }
}
