package com.priceradar.scraper.implementation;

import com.fasterxml.jackson.databind.JsonNode;
import com.priceradar.entity.Availability;
import com.priceradar.scraper.ScrapedProduct;
import com.priceradar.scraper.ScraperProperties;
import com.priceradar.scraper.ScrapingException;
import com.priceradar.scraper.ScrapingException.Reason;
import com.priceradar.scraper.strategy.OfficialApiSource;
import com.priceradar.util.PriceParser;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Integração com a API oficial do Mercado Livre (GET /items/{id}).
 * Habilitada somente quando MERCADOLIVRE_ACCESS_TOKEN está configurado.
 * Funciona para URLs de anúncio que contenham o código do item (ex.: MLB-1234567890).
 */
@Component
public class MercadoLivreApiSource implements OfficialApiSource {

    private static final Pattern ITEM_ID = Pattern.compile("(MLB)-?(\\d{6,})", Pattern.CASE_INSENSITIVE);

    private final String accessToken;
    private final RestClient client;

    public MercadoLivreApiSource(ScraperProperties properties, RestClient.Builder builder) {
        this.accessToken = properties.mercadoLivreAccessToken();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.timeoutMs());
        factory.setReadTimeout(properties.timeoutMs());
        this.client = builder.clone()
                .baseUrl("https://api.mercadolibre.com")
                .requestFactory(factory)
                .build();
    }

    @Override
    public String name() {
        return "mercado-livre-api";
    }

    @Override
    public boolean isEnabled() {
        return accessToken != null && !accessToken.isBlank();
    }

    @Override
    public boolean supports(URI uri) {
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        return host.endsWith("mercadolivre.com.br") && extractItemId(uri).isPresent()
                && (uri.getPath() == null || !uri.getPath().startsWith("/p/"));
    }

    static Optional<String> extractItemId(URI uri) {
        Matcher m = ITEM_ID.matcher(uri.getPath() == null ? "" : uri.getPath());
        return m.find() ? Optional.of(m.group(1).toUpperCase(Locale.ROOT) + m.group(2)) : Optional.empty();
    }

    @Override
    public ScrapedProduct fetch(URI uri) {
        String itemId = extractItemId(uri)
                .orElseThrow(() -> ScrapingException.permanent(Reason.INVALID_URL, "Código do anúncio não encontrado"));
        JsonNode item;
        try {
            item = client.get()
                    .uri("/items/{id}", itemId)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            HttpStatusCode status = e.getStatusCode();
            throw new ScrapingException(status.value() == 404 ? Reason.NOT_FOUND : Reason.HTTP_ERROR,
                    "API do Mercado Livre respondeu " + status.value(), status.is5xxServerError());
        } catch (ResourceAccessException e) {
            throw new ScrapingException(Reason.CONNECTION_ERROR, "Falha ao acessar a API do Mercado Livre", true, e);
        }
        if (item == null) {
            throw new ScrapingException(Reason.PARSE_ERROR, "Resposta vazia da API do Mercado Livre", true);
        }

        BigDecimal price = PriceParser.parseStructured(item.path("price").asText(null)).orElse(null);
        boolean active = "active".equalsIgnoreCase(item.path("status").asText(""));
        int quantity = item.path("available_quantity").asInt(0);
        Availability availability = active && quantity > 0 ? Availability.IN_STOCK : Availability.OUT_OF_STOCK;

        String image = item.path("pictures").path(0).path("secure_url").asText(null);
        if (image == null) {
            image = item.path("thumbnail").asText(null);
        }
        return new ScrapedProduct(
                item.path("title").asText(null),
                image,
                price,
                item.path("currency_id").asText("BRL"),
                availability,
                "Mercado Livre",
                uri.toString(),
                Instant.now(),
                name());
    }
}
