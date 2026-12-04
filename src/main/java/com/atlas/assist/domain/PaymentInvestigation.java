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

/** Audit record of one investigation. The payment token itself is never persisted. */
@Entity
@Table(name = "payment_investigations")
public class PaymentInvestigation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String tenantId;
    private UUID accountId;
    private String accountNumber;
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    private PaymentOutcome paymentOutcome;

    @Enumerated(EnumType.STRING)
    private InvestigationAction action;

    @Enumerated(EnumType.STRING)
    private CaseType eligibleCaseType;

    private Instant createdAt;

    protected PaymentInvestigation() {
    }

    public PaymentInvestigation(String tenantId, Account account, String paymentReference,
                                PaymentOutcome paymentOutcome, InvestigationAction action,
                                CaseType eligibleCaseType) {
        this.tenantId = tenantId;
        this.accountId = account.getId();
        this.accountNumber = account.getAccountNumber();
        this.paymentReference = paymentReference;
        this.paymentOutcome = paymentOutcome;
        this.action = action;
        this.eligibleCaseType = eligibleCaseType;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getTenantId() { return tenantId; }
    public UUID getAccountId() { return accountId; }
    public String getAccountNumber() { return accountNumber; }
    public String getPaymentReference() { return paymentReference; }
    public PaymentOutcome getPaymentOutcome() { return paymentOutcome; }
    public InvestigationAction getAction() { return action; }
    public CaseType getEligibleCaseType() { return eligibleCaseType; }
    public Instant getCreatedAt() { return createdAt; }
}
