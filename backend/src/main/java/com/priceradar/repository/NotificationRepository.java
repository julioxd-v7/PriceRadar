package com.priceradar.repository;

import com.priceradar.entity.DeliveryStatus;
import com.priceradar.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByDedupKey(String dedupKey);

    @EntityGraph(attributePaths = "product")
    @Query("""
            select n from Notification n
            where n.user.id = :userId
              and (:status is null or n.deliveryStatus = :status)
            """)
    Page<Notification> search(@Param("userId") Long userId,
                              @Param("status") DeliveryStatus status,
                              Pageable pageable);

    @EntityGraph(attributePaths = "product")
    List<Notification> findTop50ByProductIdOrderByCreatedAtDesc(Long productId);

    long countByUserIdAndDeliveryStatus(Long userId, DeliveryStatus status);

    long countByDeliveryStatus(DeliveryStatus status);

    long countByDeliveryStatusAndCreatedAtGreaterThanEqual(DeliveryStatus status, Instant from);

    @Query("select n.id from Notification n where n.deliveryStatus = :status and n.attempts < :maxAttempts order by n.id")
    List<Long> findIdsForRetry(@Param("status") DeliveryStatus status, @Param("maxAttempts") int maxAttempts);
}
