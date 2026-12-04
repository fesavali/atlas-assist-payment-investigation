package com.atlas.assist.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    private UUID id;

    private String tenantId;
    private String accountNumber;
    private String customerName;
    private String msisdn;

    @Enumerated(EnumType.STRING)
    private AccountStatus status;

    private Instant createdAt;

    protected Account() {
    }

    public UUID getId() { return id; }
    public String getTenantId() { return tenantId; }
    public String getAccountNumber() { return accountNumber; }
    public String getCustomerName() { return customerName; }
    public String getMsisdn() { return msisdn; }
    public AccountStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
