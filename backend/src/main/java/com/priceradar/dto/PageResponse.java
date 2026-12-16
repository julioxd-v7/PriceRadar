package com.priceradar.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** Representação estável de páginas na API (evita serializar PageImpl diretamente). */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(page.getContent().stream().map(mapper).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
