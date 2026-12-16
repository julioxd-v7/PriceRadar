package com.priceradar.scraper.strategy;

import com.priceradar.scraper.ScrapedProduct;

import java.net.URI;

/**
 * Fonte de dados via API oficial e autorizada da loja.
 * Quando habilitada e compatível com a URL, é consultada ANTES do scraping de HTML.
 */
public interface OfficialApiSource {

    String name();

    boolean isEnabled();

    boolean supports(URI uri);

    ScrapedProduct fetch(URI uri);
}
