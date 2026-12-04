package com.atlas.assist.repository;

import com.atlas.assist.domain.NotificationStatus;
import com.atlas.assist.domain.SupportCase;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupportCaseRepository extends JpaRepository<SupportCase, UUID> {

    Optional<SupportCase> findByIdAndTenantId(UUID id, String tenantId);

    Optional<SupportCase> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

    Optional<SupportCase> findByTenantIdAndInvestigationId(String tenantId, UUID investigationId);

    Page<SupportCase> findByTenantId(String tenantId, Pageable pageable);

    @Modifying
    @Query("update SupportCase c set c.notificationStatus = :status where c.id = :id and c.tenantId = :tenantId")
    int updateNotificationStatus(@Param("id") UUID id,
                                 @Param("tenantId") String tenantId,
                                 @Param("status") NotificationStatus status);
}
