package com.priceradar.scraper.strategy;

import com.priceradar.entity.Availability;

import java.math.BigDecimal;

/**
 * Resultado parcial de uma estratégia de extração. Campos não encontrados ficam nulos
 * e podem ser completados por outra estratégia de menor prioridade.
 */
public record PartialProduct(
        String name,
        String imageUrl,
        BigDecimal price,
        String currency,
        Availability availability,
        String store
) {
    public static final PartialProduct EMPTY = new PartialProduct(null, null, null, null, null, null);

    public boolean isEmpty() {
        return name == null && imageUrl == null && price == null && availability == null && store == null;
    }

    public boolean isComplete() {
        return name != null && imageUrl != null && price != null && currency != null
                && availability != null && availability != Availability.UNKNOWN && store != null;
    }

    /** Mantém os valores atuais e completa apenas os ausentes com os de {@code other}. */
    public PartialProduct fillMissingFrom(PartialProduct other) {
        if (other == null) {
            return this;
        }
        return new PartialProduct(
                name != null ? name : other.name,
                imageUrl != null ? imageUrl : other.imageUrl,
                price != null ? price : other.price,
                currency != null ? currency : other.currency,
                availability != null && availability != Availability.UNKNOWN ? availability : other.availability,
                store != null ? store : other.store);
    }
}
