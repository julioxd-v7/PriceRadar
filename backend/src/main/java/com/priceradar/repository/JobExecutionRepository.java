package com.priceradar.repository;

import com.priceradar.entity.JobExecution;
import com.priceradar.entity.JobStatus;
import com.priceradar.entity.TriggerType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface JobExecutionRepository extends JpaRepository<JobExecution, Long> {

    Optional<JobExecution> findFirstByOrderByStartedAtDesc();

    Optional<JobExecution> findFirstByTriggerTypeOrderByStartedAtDesc(TriggerType triggerType);

    Page<JobExecution> findAllByOrderByStartedAtDesc(Pageable pageable);

    long countByExecutionStatus(JobStatus status);

    List<JobExecution> findByExecutionStatusAndStartedAtBefore(JobStatus status, Instant before);
}
