package com.atlas.assist.web.dto;

import com.atlas.assist.domain.CaseStatus;
import com.atlas.assist.domain.CaseType;
import com.atlas.assist.domain.NotificationStatus;
import com.atlas.assist.domain.SupportCase;
import java.time.Instant;
import java.util.UUID;

public record SupportCaseResponse(
        UUID id,
        UUID investigationId,
        String accountNumber,
        String paymentReference,
        CaseType caseType,
        CaseStatus status,
        String notes,
        NotificationStatus notificationStatus,
        Instant createdAt) {

    public static SupportCaseResponse from(SupportCase c) {
        return new SupportCaseResponse(c.getId(), c.getInvestigationId(), c.getAccountNumber(),
                c.getPaymentReference(), c.getCaseType(), c.getStatus(), c.getNotes(),
                c.getNotificationStatus(), c.getCreatedAt());
    }
}
