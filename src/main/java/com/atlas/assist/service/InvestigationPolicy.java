package com.atlas.assist.service;

import com.atlas.assist.domain.CaseType;
import com.atlas.assist.domain.InvestigationAction;
import com.atlas.assist.domain.PaymentOutcome;
import com.atlas.assist.provider.ProviderResult;

/** The investigation rules table as one pure function, so it can be unit tested exhaustively. */
public final class InvestigationPolicy {

    public record Decision(PaymentOutcome outcome, InvestigationAction action, CaseType caseType,
                           String message, boolean exposeToken) {
    }

    private InvestigationPolicy() {
    }

    public static Decision decide(ProviderResult result) {
        PaymentOutcome outcome = result.outcome();
        return switch (outcome) {
            case APPLIED -> hasToken(result)
                    ? new Decision(outcome, InvestigationAction.RETURN_TOKEN, null,
                            "Payment was applied and a token is available. Share the existing token with the "
                                    + "customer. No case is needed.", true)
                    : new Decision(outcome, InvestigationAction.CREATE_CASE, CaseType.TOKEN_MISSING_REVIEW,
                            "Payment was applied but no token is available. A review case can be created.", false);
            case PENDING -> new Decision(outcome, InvestigationAction.WAIT, null,
                    "Payment is still pending with the provider. Ask the customer to wait and check again "
                            + "shortly. No case is needed.", false);
            case REVERSED -> new Decision(outcome, InvestigationAction.CREATE_CASE, CaseType.REVERSED_PAYMENT_REVIEW,
                    "Payment was reversed and no token will be issued. A review case can be created.", false);
            case NOT_FOUND -> new Decision(outcome, InvestigationAction.CREATE_CASE, CaseType.MISSING_PAYMENT,
                    "No payment with this reference was found for the account. A missing-payment case "
                            + "can be created.", false);
            case PROVIDER_UNAVAILABLE -> providerUnavailable();
        };
    } 

    public static Decision providerUnavailable() {
        return new Decision(PaymentOutcome.PROVIDER_UNAVAILABLE, InvestigationAction.RETRY_LATER, null,
                "The payment provider is unavailable, so the payment status could not be confirmed. "
                        + "Please retry shortly. This does not mean the payment is missing.", false);
    }

    private static boolean hasToken(ProviderResult result) {
        return result.token() != null && !result.token().isBlank();
    }
}
