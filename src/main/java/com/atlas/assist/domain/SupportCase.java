package com.atlas.assist.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "support_cases")
public class SupportCase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String tenantId;
    private UUID investigationId;
    private String accountNumber;
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    private CaseType caseType;

    @Enumerated(EnumType.STRING)
    private CaseStatus status;

    private String notes;
    private String idempotencyKey;
    private String requestHash;

    @Enumerated(EnumType.STRING)
    private NotificationStatus notificationStatus;

    private Instant createdAt;

    protected SupportCase() {
    }

    public SupportCase(String tenantId, PaymentInvestigation investigation, String notes,
                       String idempotencyKey, String requestHash) {
        this.tenantId = tenantId;
        this.investigationId = investigation.getId();
        this.accountNumber = investigation.getAccountNumber();
        this.paymentReference = investigation.getPaymentReference();
        this.caseType = investigation.getEligibleCaseType();
        this.status = CaseStatus.OPEN;
        this.notes = notes;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.notificationStatus = NotificationStatus.PENDING;
        this.createdAt = Instant.now();
    }

    public void markNotification(NotificationStatus notificationStatus) {
        this.notificationStatus = notificationStatus;
    }

    public UUID getId() { return id; }
    public String getTenantId() { return tenantId; }
    public UUID getInvestigationId() { return investigationId; }
    public String getAccountNumber() { return accountNumber; }
    public String getPaymentReference() { return paymentReference; }
    public CaseType getCaseType() { return caseType; }
    public CaseStatus getStatus() { return status; }
    public String getNotes() { return notes; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestHash() { return requestHash; }
    public NotificationStatus getNotificationStatus() { return notificationStatus; }
    public Instant getCreatedAt() { return createdAt; }
}
