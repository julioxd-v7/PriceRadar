package com.priceradar.service;

import com.priceradar.notification.NotificationService;
import org.springframework.stereotype.Service;

/**
 * Ponto único de monitoramento de um produto, usado tanto pela verificação manual
 * quanto pelo agendador: coleta, comparação e geração/envio de notificações.
 */
@Service
public class ProductMonitorService {

    private final PriceCheckService priceCheckService;
    private final NotificationService notificationService;

    public ProductMonitorService(PriceCheckService priceCheckService, NotificationService notificationService) {
        this.priceCheckService = priceCheckService;
        this.notificationService = notificationService;
    }

    public CheckOutcome monitor(Long productId, Long jobExecutionId) {
        CheckOutcome outcome = priceCheckService.check(productId, jobExecutionId);
        if (!outcome.success()) {
            return outcome;
        }
        int notifications = notificationService.processOutcome(outcome);
        return outcome.withNotifications(notifications);
    }
}
