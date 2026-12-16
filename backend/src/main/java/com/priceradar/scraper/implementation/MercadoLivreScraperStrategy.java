package com.priceradar.scraper.implementation;

import com.priceradar.entity.Availability;
import com.priceradar.scraper.strategy.AvailabilityDetector;
import com.priceradar.scraper.strategy.PartialProduct;
import com.priceradar.scraper.strategy.ScraperStrategy;
import com.priceradar.util.PriceParser;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Locale;

/**
 * Coletor específico para páginas de anúncio do Mercado Livre.
 * Os seletores refletem a estrutura "ui-pdp" e podem mudar; por isso as estratégias
 * genéricas (JSON-LD e meta tags) continuam como reserva.
 */
@Component
public class MercadoLivreScraperStrategy implements ScraperStrategy {

    @Override
    public String name() {
        return "mercado-livre-html";
    }

    @Override
    public int priority() {
        return 100;
    }

    @Override
    public boolean supports(URI uri) {
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        return host.contains("mercadolivre.com") || host.contains("mercadolibre.com");
    }

    @Override
    public PartialProduct extract(Document doc, URI uri) {
        Element title = doc.selectFirst("h1.ui-pdp-title");
        String name = title == null ? null : title.text();

        BigDecimal price = null;
        Element metaPrice = doc.selectFirst("meta[itemprop=price]");
        if (metaPrice != null) {
            price = PriceParser.parseStructured(metaPrice.attr("content")).orElse(null);
        }
        if (price == null) {
            Element amount = doc.selectFirst(".ui-pdp-price__second-line .andes-money-amount");
            if (amount != null) {
                Element fraction = amount.selectFirst(".andes-money-amount__fraction");
                Element cents = amount.selectFirst(".andes-money-amount__cents");
                if (fraction != null) {
                    String raw = fraction.text() + (cents != null ? "," + cents.text() : "");
                    price = PriceParser.parse(raw).orElse(null);
                }
            }
        }

        Element img = doc.selectFirst("figure.ui-pdp-gallery__figure img, img.ui-pdp-image");
        String image = null;
        if (img != null) {
            image = img.hasAttr("data-zoom") ? img.absUrl("data-zoom") : img.absUrl("src");
        }

        Availability availability = null;
        String stockText = doc.select(".ui-pdp-stock-information, .ui-pdp-buybox__quantity, .ui-pdp-message").text();
        if (!stockText.isBlank()) {
            String normalized = stockText.toLowerCase(Locale.ROOT);
            if (normalized.contains("estoque disponível") || normalized.contains("disponíveis")
                    || normalized.contains("último disponível")) {
                availability = Availability.IN_STOCK;
            } else if (normalized.contains("pausad") || normalized.contains("esgotad")
                    || normalized.contains("indisponível")) {
                availability = Availability.OUT_OF_STOCK;
            }
        }
        if (availability == null) {
            availability = AvailabilityDetector.fromPageText(doc);
        }
        return new PartialProduct(name, image, price, price != null ? "BRL" : null, availability, "Mercado Livre");
    }
}
