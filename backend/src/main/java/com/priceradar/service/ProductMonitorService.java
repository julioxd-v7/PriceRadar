package com.priceradar.service;

import org.springframework.stereotype.Service;

/**
 * Ponto único de monitoramento de um produto, usado tanto pela verificação manual
 * quanto pelo agendador: coleta + comparação (+ notificações, quando aplicável).
 */
@Service
public class ProductMonitorService {

    private final PriceCheckService priceCheckService;

    public ProductMonitorService(PriceCheckService priceCheckService) {
        this.priceCheckService = priceCheckService;
    }

    public CheckOutcome monitor(Long productId, Long jobExecutionId) {
        return priceCheckService.check(productId, jobExecutionId);
    }
}
