package com.priceradar.repository;

import com.priceradar.entity.MonitoringStatus;
import com.priceradar.entity.Product;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.Locale;

/** Filtros combináveis para a listagem de produtos. */
public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> ownedBy(Long userId) {
        return (root, q, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    public static Specification<Product> store(String store) {
        if (store == null || store.isBlank()) return null;
        return (root, q, cb) -> cb.equal(cb.lower(root.get("store")), store.trim().toLowerCase(Locale.ROOT));
    }

    public static Specification<Product> status(MonitoringStatus status) {
        if (status == null) return null;
        return (root, q, cb) -> cb.equal(root.get("monitoringStatus"), status);
    }

    public static Specification<Product> minPrice(BigDecimal min) {
        if (min == null) return null;
        return (root, q, cb) -> cb.greaterThanOrEqualTo(root.get("currentPrice"), min);
    }

    public static Specification<Product> maxPrice(BigDecimal max) {
        if (max == null) return null;
        return (root, q, cb) -> cb.lessThanOrEqualTo(root.get("currentPrice"), max);
    }

    public static Specification<Product> onlyDrops(Boolean onlyDrops) {
        if (onlyDrops == null || !onlyDrops) return null;
        return (root, q, cb) -> cb.lessThan(root.get("currentPrice"), root.get("previousPrice"));
    }

    public static Specification<Product> withFailures(Boolean withFailures) {
        if (withFailures == null || !withFailures) return null;
        return (root, q, cb) -> cb.greaterThan(root.get("consecutiveFailures"), 0);
    }

    public static Specification<Product> search(String term) {
        if (term == null || term.isBlank()) return null;
        String like = "%" + term.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return (root, q, cb) -> cb.like(cb.lower(root.get("name")), like, '\\');
    }
}
