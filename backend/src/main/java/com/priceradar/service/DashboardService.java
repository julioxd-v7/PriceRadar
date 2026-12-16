package com.priceradar.service;

import com.priceradar.config.SchedulerProperties;
import com.priceradar.dto.DashboardResponse;
import com.priceradar.dto.DashboardResponse.LastRun;
import com.priceradar.dto.ProductDtos.ProductSummaryResponse;
import com.priceradar.entity.DeliveryStatus;
import com.priceradar.entity.MonitoringStatus;
import com.priceradar.entity.TriggerType;
import com.priceradar.mapper.ProductMapper;
import com.priceradar.repository.JobExecutionRepository;
import com.priceradar.repository.NotificationRepository;
import com.priceradar.repository.ProductRepository;
import com.priceradar.util.Money;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static com.priceradar.repository.ProductSpecifications.onlyDrops;
import static com.priceradar.repository.ProductSpecifications.ownedBy;

@Service
public class DashboardService {

    private final ProductRepository productRepository;
    private final NotificationRepository notificationRepository;
    private final JobExecutionRepository jobRepository;
    private final PriceStatisticsService statisticsService;
    private final SchedulerProperties schedulerProperties;

    public DashboardService(ProductRepository productRepository,
                            NotificationRepository notificationRepository,
                            JobExecutionRepository jobRepository,
                            PriceStatisticsService statisticsService,
                            SchedulerProperties schedulerProperties) {
        this.productRepository = productRepository;
        this.notificationRepository = notificationRepository;
        this.jobRepository = jobRepository;
        this.statisticsService = statisticsService;
        this.schedulerProperties = schedulerProperties;
    }

    @Transactional(readOnly = true)
    public DashboardResponse forUser(Long userId) {
        LastRun lastRun = jobRepository.findFirstByTriggerTypeOrderByStartedAtDesc(TriggerType.SCHEDULED)
                .map(j -> new LastRun(j.getId(), j.getStartedAt(), j.getFinishedAt(), j.getExecutionStatus().name(),
                        j.getTotalProducts(), j.getSuccessfulCollections(), j.getFailedCollections(),
                        j.getNotificationsGenerated()))
                .orElse(null);

        List<ProductSummaryResponse> recentDrops = productRepository.findAll(
                        Specification.where(ownedBy(userId)).and(onlyDrops(true)),
                        PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "lastCheckedAt")))
                .map(p -> ProductMapper.toSummary(p, statisticsService.sparkline(p.getId())))
                .getContent();

        BigDecimal savings = productRepository.potentialSavings(userId);

        return new DashboardResponse(
                productRepository.countByUserId(userId),
                productRepository.countByUserIdAndMonitoringStatus(userId, MonitoringStatus.ACTIVE),
                productRepository.countDropsByUserId(userId),
                notificationRepository.countByUserIdAndDeliveryStatus(userId, DeliveryStatus.SENT),
                Money.scale(savings == null ? BigDecimal.ZERO : savings),
                productRepository.countByUserIdAndConsecutiveFailuresGreaterThan(userId, 0),
                lastRun,
                schedulerProperties.nextExecution(),
                recentDrops);
    }
}
