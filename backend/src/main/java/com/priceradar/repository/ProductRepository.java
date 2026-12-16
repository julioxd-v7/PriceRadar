package com.priceradar.repository;

import com.priceradar.entity.MonitoringStatus;
import com.priceradar.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    Optional<Product> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndUrl(Long userId, String url);

    List<Product> findAllByUserId(Long userId);

    @Query("select p.id from Product p where p.monitoringStatus = :status order by p.id")
    List<Long> findIdsByMonitoringStatus(@Param("status") MonitoringStatus status);

    @Query("select distinct p.store from Product p where p.user.id = :userId order by p.store")
    List<String> findDistinctStoresByUserId(@Param("userId") Long userId);

    long countByConsecutiveFailuresGreaterThan(int failures);
}
