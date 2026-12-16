package com.priceradar.scraper;

import org.jsoup.nodes.Document;

import java.net.URI;

/** Abstração da camada HTTP para permitir testes com páginas HTML controladas. */
public interface PageFetcher {

    FetchResult fetch(URI uri);

    record FetchResult(Document document, URI finalUri, int attempts) {
    }
}
