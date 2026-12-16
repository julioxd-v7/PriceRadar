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

/** Extrai dados de Open Graph, meta tags de produto e microdados (itemprop). */
@Component
public class MetaTagScraperStrategy implements ScraperStrategy {

    @Override
    public String name() {
        return "meta-tags";
    }

    @Override
    public int priority() {
        return 40;
    }

    @Override
    public boolean supports(URI uri) {
        return true;
    }

    @Override
    public PartialProduct extract(Document doc, URI uri) {
        String name = firstNonBlank(meta(doc, "og:title"), itempropText(doc, "name"));
        String image = firstNonBlank(meta(doc, "og:image:secure_url"), meta(doc, "og:image"),
                itempropAttr(doc, "image", "abs:src"), itempropAttr(doc, "image", "abs:content"));
        String store = meta(doc, "og:site_name");

        BigDecimal price = PriceParser.parseStructured(firstNonBlank(
                meta(doc, "product:price:amount"),
                meta(doc, "og:price:amount"),
                itempropAttr(doc, "price", "content"))).orElse(null);
        if (price == null) {
            price = PriceParser.parse(itempropText(doc, "price")).orElse(null);
        }
        String currency = firstNonBlank(meta(doc, "product:price:currency"), meta(doc, "og:price:currency"),
                itempropAttr(doc, "priceCurrency", "content"));

        Availability availability = AvailabilityDetector.fromSchemaOrg(firstNonBlank(
                meta(doc, "product:availability"),
                meta(doc, "og:availability"),
                itempropAttr(doc, "availability", "href"),
                itempropAttr(doc, "availability", "content")));
        if (availability == null) {
            String raw = firstNonBlank(meta(doc, "product:availability"), meta(doc, "og:availability"));
            if (raw != null) {
                String v = raw.toLowerCase();
                if (v.contains("out") || v.contains("oos")) availability = Availability.OUT_OF_STOCK;
                else if (v.contains("in stock") || v.equals("instock")) availability = Availability.IN_STOCK;
            }
        }
        return new PartialProduct(name, image, price, currency, availability, store);
    }

    private static String meta(Document doc, String property) {
        Element el = doc.selectFirst("meta[property=" + property + "], meta[name=" + property + "]");
        return el == null ? null : blankToNull(el.attr("content"));
    }

    private static String itempropAttr(Document doc, String prop, String attr) {
        Element el = doc.selectFirst("[itemprop=" + prop + "]");
        return el == null ? null : blankToNull(el.attr(attr));
    }

    private static String itempropText(Document doc, String prop) {
        Element el = doc.selectFirst("[itemprop=" + prop + "]");
        return el == null ? null : blankToNull(el.text());
    }

    static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return null;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
