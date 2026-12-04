package com.atlas.assist.web.dto;

import com.atlas.assist.domain.CaseType;
import com.atlas.assist.domain.InvestigationAction;
import com.atlas.assist.domain.PaymentInvestigation;
import com.atlas.assist.domain.PaymentOutcome;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.UUID;

public record InvestigationResponse(
        UUID investigationId,
        String accountNumber,
        String paymentReference,
        PaymentOutcome paymentOutcome,
        InvestigationAction action,
        CaseType eligibleCaseType,
        @JsonInclude(JsonInclude.Include.NON_NULL) String token,
        String message,
        Instant investigatedAt) {

    public static InvestigationResponse from(PaymentInvestigation inv, String token, String message) {
        return new InvestigationResponse(inv.getId(), inv.getAccountNumber(), inv.getPaymentReference(),
                inv.getPaymentOutcome(), inv.getAction(), inv.getEligibleCaseType(), token, message,
                inv.getCreatedAt());
    }
}
