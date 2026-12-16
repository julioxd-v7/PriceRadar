package com.priceradar.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.scheduling.support.CronExpression;

import java.time.ZoneId;
import java.time.ZonedDateTime;

@ConfigurationProperties(prefix = "priceradar.scheduler")
public record SchedulerProperties(String cron, boolean enabled) {

    public static final String ZONE = "America/Recife";

    public SchedulerProperties {
        if (cron == null || cron.isBlank()) {
            cron = "0 0 0 * * *";
        }
    }

    /** Próximo disparo do cron no fuso America/Recife, ou nulo se o agendador estiver desligado. */
    public ZonedDateTime nextExecution() {
        if (!enabled) {
            return null;
        }
        return CronExpression.parse(cron).next(ZonedDateTime.now(ZoneId.of(ZONE)));
    }
}
