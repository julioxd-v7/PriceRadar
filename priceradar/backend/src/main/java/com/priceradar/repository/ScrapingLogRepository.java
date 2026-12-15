package com.priceradar.repository;

import com.priceradar.entity.ScrapingLog;
import com.priceradar.entity.ScrapingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScrapingLogRepository extends JpaRepository<ScrapingLog, Long> {

    @Query("""
            select l from ScrapingLog l
            where (:status is null or l.executionStatus = :status)
              and (:productId is null or l.productId = :productId)
              and (:jobId is null or l.jobExecutionId = :jobId)
            """)
    Page<ScrapingLog> search(@Param("status") ScrapingStatus status,
                             @Param("productId") Long productId,
                             @Param("jobId") Long jobId,
                             Pageable pageable);
}
