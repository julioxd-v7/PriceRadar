package com.priceradar.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "price_history")
public class PriceHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    /** Pode ser nulo quando o produto está indisponível e a loja não exibe preço. */
    @Column(precision = 14, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Availability availability = Availability.UNKNOWN;

    @Column(name = "collected_at", nullable = false)
    private Instant collectedAt;

    protected PriceHistory() {
    }

    public PriceHistory(Product product, BigDecimal price, Availability availability, Instant collectedAt) {
        this.product = product;
        this.price = price;
        this.availability = availability;
        this.collectedAt = collectedAt;
    }

    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public BigDecimal getPrice() { return price; }
    public Availability getAvailability() { return availability; }
    public Instant getCollectedAt() { return collectedAt; }
}
