package com.priceradar.scraper.implementation;

import com.priceradar.scraper.strategy.AvailabilityDetector;
import com.priceradar.scraper.strategy.PartialProduct;
import com.priceradar.scraper.strategy.ScraperStrategy;
import com.priceradar.util.PriceParser;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;

/**
 * Última reserva: heurísticas sobre seletores comuns de preço, título e imagem.
 * Ignora valores riscados (preço "de") e de parcelamento.
 */
@Component
public class GenericHtmlScraperStrategy implements ScraperStrategy {

    private static final List<String> PRICE_SELECTORS = List.of(
            "[data-testid*=price]:not([data-testid*=old]):not([data-testid*=installment])",
            "[class*=final-price]", "[class*=finalPrice]", "[class*=price-current]", "[class*=priceSales]",
            "[class*=sale-price]", "[class*=preco-por]", "[class*=price]:not([class*=old]):not([class*=installment])"
                    + ":not([class*=parcel]):not(del):not(s)"
    );

    @Override
    public String name() {
        return "generic-html";
    }

    @Override
    public int priority() {
        return 0;
    }

    @Override
    public boolean supports(URI uri) {
        return true;
    }

    @Override
    public PartialProduct extract(Document doc, URI uri) {
        Element h1 = doc.selectFirst("h1");
        String name = h1 != null && !h1.text().isBlank() ? h1.text() : doc.title();

        BigDecimal price = null;
        for (String selector : PRICE_SELECTORS) {
            for (Element el : doc.select(selector)) {
                if (isStrikethrough(el)) continue;
                String text = el.ownText().isBlank() ? el.text() : el.ownText();
                if (!text.contains("R$") && !text.matches(".*\\d+[.,]\\d{2}.*")) continue;
                if (text.toLowerCase().contains("x de") || text.toLowerCase().contains("parcela")) continue;
                price = PriceParser.parse(text).orElse(null);
                if (price != null) break;
            }
            if (price != null) break;
        }

        Element img = doc.selectFirst("main img[src], #product img[src], [class*=product] img[src], img[src]");
        String image = img == null ? null : img.absUrl("src");

        return new PartialProduct(name, image, price, price != null ? "BRL" : null,
                AvailabilityDetector.fromPageText(doc), null);
    }

    private static boolean isStrikethrough(Element el) {
        for (Element e = el; e != null; e = e.parent()) {
            String tag = e.tagName();
            if (tag.equals("del") || tag.equals("s") || tag.equals("strike")) return true;
            String cls = e.className().toLowerCase();
            if (cls.contains("old") || cls.contains("from") || cls.contains("list-price") || cls.contains("riscado")) {
                return true;
            }
            if (tag.equals("body")) break;
        }
        return false;
    }
}
