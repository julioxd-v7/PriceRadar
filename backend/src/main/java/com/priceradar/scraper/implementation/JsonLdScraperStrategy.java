package com.priceradar.scraper.implementation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Extrai dados do bloco JSON-LD schema.org/Product, presente na maioria dos
 * e-commerces por motivos de SEO. É a fonte genérica mais confiável.
 */
@Component
public class JsonLdScraperStrategy implements ScraperStrategy {

    private final ObjectMapper objectMapper;

    public JsonLdScraperStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String name() {
        return "json-ld";
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public boolean supports(URI uri) {
        return true;
    }

    @Override
    public PartialProduct extract(Document document, URI uri) {
        for (Element script : document.select("script[type=application/ld+json]")) {
            JsonNode root;
            try {
                root = objectMapper.readTree(script.data());
            } catch (Exception malformed) {
                continue;
            }
            for (JsonNode node : flatten(root)) {
                if (isType(node, "Product")) {
                    PartialProduct product = fromProductNode(node);
                    if (!product.isEmpty()) {
                        return product;
                    }
                }
            }
        }
        return PartialProduct.EMPTY;
    }

    private PartialProduct fromProductNode(JsonNode product) {
        String name = text(product.get("name"));
        String image = firstImage(product.get("image"));
        String store = null;

        BigDecimal price = null;
        String currency = null;
        Availability availability = null;

        for (JsonNode offer : asList(product.get("offers"))) {
            BigDecimal candidate = PriceParser.parseStructured(text(offer.get("price"))).orElse(null);
            if (candidate == null) {
                candidate = PriceParser.parseStructured(text(offer.get("lowPrice"))).orElse(null);
            }
            if (candidate == null && offer.has("priceSpecification")) {
                for (JsonNode spec : asList(offer.get("priceSpecification"))) {
                    candidate = PriceParser.parseStructured(text(spec.get("price"))).orElse(null);
                    if (candidate != null) break;
                }
            }
            Availability offerAvailability = AvailabilityDetector.fromSchemaOrg(text(offer.get("availability")));
            if (candidate != null && (price == null || candidate.compareTo(price) < 0)) {
                price = candidate;
                currency = text(offer.get("priceCurrency"));
                availability = offerAvailability;
            } else if (availability == null) {
                availability = offerAvailability;
            }
            JsonNode seller = offer.get("seller");
            if (store == null && seller != null) {
                store = text(seller.get("name"));
            }
        }
        return new PartialProduct(name, image, price, currency, availability, store);
    }

    private static List<JsonNode> flatten(JsonNode root) {
        List<JsonNode> nodes = new ArrayList<>();
        if (root == null) {
            return nodes;
        }
        if (root.isArray()) {
            root.forEach(n -> nodes.addAll(flatten(n)));
        } else if (root.isObject()) {
            nodes.add(root);
            if (root.has("@graph")) {
                nodes.addAll(flatten(root.get("@graph")));
            }
            if (root.has("mainEntity")) {
                nodes.addAll(flatten(root.get("mainEntity")));
            }
        }
        return nodes;
    }

    private static boolean isType(JsonNode node, String type) {
        JsonNode t = node.get("@type");
        if (t == null) return false;
        if (t.isTextual()) return t.asText().equalsIgnoreCase(type) || t.asText().endsWith("/" + type);
        if (t.isArray()) {
            for (JsonNode item : t) {
                if (item.asText().equalsIgnoreCase(type)) return true;
            }
        }
        return false;
    }

    private static List<JsonNode> asList(JsonNode node) {
        List<JsonNode> list = new ArrayList<>();
        if (node == null || node.isNull()) return list;
        if (node.isArray()) node.forEach(list::add);
        else list.add(node);
        // AggregateOffer pode conter "offers" aninhadas
        List<JsonNode> nested = new ArrayList<>();
        for (JsonNode n : list) {
            if (n.has("offers")) nested.addAll(asList(n.get("offers")));
        }
        list.addAll(nested);
        return list;
    }

    private static String firstImage(JsonNode image) {
        if (image == null || image.isNull()) return null;
        if (image.isTextual()) return image.asText();
        if (image.isArray() && !image.isEmpty()) return firstImage(image.get(0));
        if (image.isObject()) return text(image.has("url") ? image.get("url") : image.get("contentUrl"));
        return null;
    }

    private static String text(JsonNode node) {
        if (node == null || node.isNull() || node.isContainerNode()) return null;
        String value = node.asText();
        return value == null || value.isBlank() ? null : value.trim();
    }
}
