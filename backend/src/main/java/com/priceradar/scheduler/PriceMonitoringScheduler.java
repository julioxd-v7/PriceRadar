package com.priceradar.scheduler;

import com.priceradar.config.SchedulerProperties;
import com.priceradar.entity.TriggerType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Disparo automático diário. Roda no servidor, sem depender de usuário conectado.
 * Padrão: todos os dias às 00:00 no fuso America/Recife (configurável por SCHEDULER_CRON).
 */
@Component
public class PriceMonitoringScheduler {

    private static final Logger log = LoggerFactory.getLogger(PriceMonitoringScheduler.class);

    private final MonitoringJobService jobService;
    private final SchedulerProperties properties;

    public PriceMonitoringScheduler(MonitoringJobService jobService, SchedulerProperties properties) {
        this.jobService = jobService;
        this.properties = properties;
    }

    @Scheduled(cron = "${priceradar.scheduler.cron:0 0 0 * * *}", zone = SchedulerProperties.ZONE)
    public void runDaily() {
        if (!properties.enabled()) {
            log.info("Agendador desabilitado (SCHEDULER_ENABLED=false); execução diária ignorada");
            return;
        }
        jobService.run(TriggerType.SCHEDULED);
    }
}
