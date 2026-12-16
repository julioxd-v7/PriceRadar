package com.priceradar.scraper.strategy;

import com.priceradar.entity.Availability;
import org.jsoup.nodes.Document;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Interpretação de disponibilidade a partir de schema.org e de textos da página. */
public final class AvailabilityDetector {

    private static final Pattern OUT_OF_STOCK_TEXT = Pattern.compile(
            "\\b(indisponivel|esgotado|fora de estoque|sem estoque|produto indisponivel|avise-me quando chegar"
                    + "|out of stock|sold out|currently unavailable)\\b");

    private AvailabilityDetector() {
    }

    /** Valores como "https://schema.org/InStock", "OutOfStock", "SoldOut". */
    public static Availability fromSchemaOrg(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.toLowerCase(Locale.ROOT);
        if (v.contains("outofstock") || v.contains("soldout") || v.contains("discontinued")) {
            return Availability.OUT_OF_STOCK;
        }
        if (v.contains("instock") || v.contains("limitedavailability") || v.contains("onlineonly")
                || v.contains("instoreonly") || v.contains("preorder") || v.contains("backorder")) {
            return Availability.IN_STOCK;
        }
        return null;
    }

    /**
     * Procura avisos de indisponibilidade em áreas relevantes da página
     * (título principal, botões de compra e mensagens de estoque).
     */
    public static Availability fromPageText(Document doc) {
        String text = doc.select("h1, [class*=stock], [class*=estoque], [class*=availability], [class*=unavailable], "
                        + "[class*=indisponivel], [class*=soldout], [class*=esgotado], button, [role=alert]")
                .text();
        if (OUT_OF_STOCK_TEXT.matcher(normalize(text)).find()) {
            return Availability.OUT_OF_STOCK;
        }
        return null;
    }

    static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
