package com.atlas.assist.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlas.assist.domain.CaseType;
import com.atlas.assist.domain.InvestigationAction;
import com.atlas.assist.domain.PaymentOutcome;
import com.atlas.assist.provider.ProviderResult;
import org.junit.jupiter.api.Test;

/** One test per row of the investigation rules table. */
class InvestigationPolicyTest {

    @Test
    void appliedWithToken_returnsToken_noCase() {
        var d = InvestigationPolicy.decide(ProviderResult.applied("TOK-1"));
        assertThat(d.action()).isEqualTo(InvestigationAction.RETURN_TOKEN);
        assertThat(d.caseType()).isNull();
        assertThat(d.exposeToken()).isTrue();
    }

    @Test
    void appliedWithBlankToken_countsAsMissing() {
        var d = InvestigationPolicy.decide(ProviderResult.applied("   "));
        assertThat(d.action()).isEqualTo(InvestigationAction.CREATE_CASE);
        assertThat(d.caseType()).isEqualTo(CaseType.TOKEN_MISSING_REVIEW);
        assertThat(d.exposeToken()).isFalse();
    }

    @Test
    void appliedWithoutToken_allowsReviewCase() {
        var d = InvestigationPolicy.decide(ProviderResult.applied(null));
        assertThat(d.action()).isEqualTo(InvestigationAction.CREATE_CASE);
        assertThat(d.caseType()).isEqualTo(CaseType.TOKEN_MISSING_REVIEW);
    }

    @Test
    void pending_advisesWaiting_noCase() {
        var d = InvestigationPolicy.decide(ProviderResult.of(PaymentOutcome.PENDING));
        assertThat(d.action()).isEqualTo(InvestigationAction.WAIT);
        assertThat(d.caseType()).isNull();
    }

    @Test
    void reversed_allowsReviewCase_andNeverExposesToken() {
        var d = InvestigationPolicy.decide(new ProviderResult(PaymentOutcome.REVERSED, "TOK-STALE"));
        assertThat(d.action()).isEqualTo(InvestigationAction.CREATE_CASE);
        assertThat(d.caseType()).isEqualTo(CaseType.REVERSED_PAYMENT_REVIEW);
        assertThat(d.exposeToken()).isFalse();
    }

    @Test
    void notFound_allowsMissingPaymentCase() {
        var d = InvestigationPolicy.decide(ProviderResult.of(PaymentOutcome.NOT_FOUND));
        assertThat(d.action()).isEqualTo(InvestigationAction.CREATE_CASE);
        assertThat(d.caseType()).isEqualTo(CaseType.MISSING_PAYMENT);
    }

    @Test
    void providerUnavailable_advisesRetry_neverMissingPayment() {
        var d = InvestigationPolicy.providerUnavailable();
        assertThat(d.outcome()).isEqualTo(PaymentOutcome.PROVIDER_UNAVAILABLE);
        assertThat(d.action()).isEqualTo(InvestigationAction.RETRY_LATER);
        assertThat(d.caseType()).isNull();
        assertThat(d.outcome()).isNotEqualTo(PaymentOutcome.NOT_FOUND);
    }
}
