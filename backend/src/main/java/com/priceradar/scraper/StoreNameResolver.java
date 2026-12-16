package com.priceradar.scraper;

import java.net.URI;
import java.util.Locale;
import java.util.Map;

/** Determina o nome amigável da loja a partir do domínio. */
public final class StoreNameResolver {

    private static final Map<String, String> KNOWN = Map.ofEntries(
            Map.entry("mercadolivre.com.br", "Mercado Livre"),
            Map.entry("amazon.com.br", "Amazon"),
            Map.entry("magazineluiza.com.br", "Magazine Luiza"),
            Map.entry("magalu.com", "Magazine Luiza"),
            Map.entry("kabum.com.br", "KaBuM!"),
            Map.entry("americanas.com.br", "Americanas"),
            Map.entry("casasbahia.com.br", "Casas Bahia"),
            Map.entry("pontofrio.com.br", "Ponto"),
            Map.entry("submarino.com.br", "Submarino"),
            Map.entry("pichau.com.br", "Pichau"),
            Map.entry("terabyteshop.com.br", "Terabyte"),
            Map.entry("netshoes.com.br", "Netshoes"),
            Map.entry("centauro.com.br", "Centauro"),
            Map.entry("fastshop.com.br", "Fast Shop"),
            Map.entry("carrefour.com.br", "Carrefour"),
            Map.entry("shopee.com.br", "Shopee"),
            Map.entry("aliexpress.com", "AliExpress")
    );

    private StoreNameResolver() {
    }

    public static String resolve(URI uri, String siteNameHint) {
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> e : KNOWN.entrySet()) {
            if (host.equals(e.getKey()) || host.endsWith("." + e.getKey())) {
                return e.getValue();
            }
        }
        if (siteNameHint != null && !siteNameHint.isBlank() && siteNameHint.length() <= 60) {
            return siteNameHint.trim();
        }
        return fromHost(host);
    }

    static String fromHost(String host) {
        String h = host.startsWith("www.") ? host.substring(4) : host;
        String[] parts = h.split("\\.");
        String label = parts.length > 0 ? parts[0] : h;
        if (label.isEmpty()) return "Loja desconhecida";
        return Character.toUpperCase(label.charAt(0)) + label.substring(1);
    }
}
