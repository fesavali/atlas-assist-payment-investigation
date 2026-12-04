package com.atlas.assist.provider;

import com.atlas.assist.domain.PaymentOutcome;

/** What the payment provider told us. Provider downtime is signalled by an exception, never by an outcome. */
public record ProviderResult(PaymentOutcome outcome, String token) {

    public static ProviderResult of(PaymentOutcome outcome) {
        return new ProviderResult(outcome, null);
    }

    public static ProviderResult applied(String token) {
        return new ProviderResult(PaymentOutcome.APPLIED, token);
    }
}
