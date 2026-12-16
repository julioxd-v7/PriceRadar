package com.priceradar.scraper.strategy;

import org.jsoup.nodes.Document;

import java.net.URI;

/**
 * Estratégia de extração de dados de uma página de produto (Strategy Pattern).
 * <p>
 * Estratégias específicas de loja têm prioridade alta; estratégias genéricas
 * (dados estruturados, meta tags, heurísticas) servem de reserva. Nenhuma
 * estratégia depende de um seletor HTML único e universal.
 */
public interface ScraperStrategy {

    /** Identificador gravado em scraping_logs.strategy. */
    String name();

    /** Maior valor = executada primeiro. */
    int priority();

    boolean supports(URI uri);

    PartialProduct extract(Document document, URI uri);
}
