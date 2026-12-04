package com.atlas.assist.repository;

import com.atlas.assist.domain.PaymentInvestigation;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentInvestigationRepository extends JpaRepository<PaymentInvestigation, UUID> {

    Optional<PaymentInvestigation> findByIdAndTenantId(UUID id, String tenantId);
}
