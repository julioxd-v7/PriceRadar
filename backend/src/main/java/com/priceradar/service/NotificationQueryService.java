package com.priceradar.service;

import com.priceradar.dto.NotificationDtos.NotificationResponse;
import com.priceradar.dto.PageResponse;
import com.priceradar.entity.DeliveryStatus;
import com.priceradar.mapper.NotificationMapper;
import com.priceradar.repository.NotificationRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Consultas de notificações (somente leitura). */
@Service
public class NotificationQueryService {

    private final NotificationRepository repository;

    public NotificationQueryService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(Long userId, DeliveryStatus status, Pageable pageable) {
        return PageResponse.of(repository.search(userId, status, pageable), NotificationMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> forProduct(Long productId) {
        return repository.findTop50ByProductIdOrderByCreatedAtDesc(productId).stream()
                .map(NotificationMapper::toResponse)
                .toList();
    }
}
