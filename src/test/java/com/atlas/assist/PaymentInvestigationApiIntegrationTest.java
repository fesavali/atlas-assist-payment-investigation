package com.atlas.assist;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class PaymentInvestigationApiIntegrationTest extends ApiTestSupport {

    @Test
    void appliedWithToken_returnsExistingToken_noCase() throws Exception {
        postInvestigation(ALPHA, "ACC-1001", "REF-1001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentOutcome").value("APPLIED"))
                .andExpect(jsonPath("$.action").value("RETURN_TOKEN"))
                .andExpect(jsonPath("$.token").value("TOK-ALPHA-48213907"))
                .andExpect(jsonPath("$.eligibleCaseType").value(nullValue()));
    }

    @Test
    void appliedWithoutToken_allowsReviewCase() throws Exception {
        postInvestigation(ALPHA, "ACC-1001", "REF-1002")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentOutcome").value("APPLIED"))
                .andExpect(jsonPath("$.action").value("CREATE_CASE"))
                .andExpect(jsonPath("$.eligibleCaseType").value("TOKEN_MISSING_REVIEW"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void pending_advisesWaiting_noCase() throws Exception {
        postInvestigation(ALPHA, "ACC-1001", "REF-1003")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentOutcome").value("PENDING"))
                .andExpect(jsonPath("$.action").value("WAIT"))
                .andExpect(jsonPath("$.eligibleCaseType").value(nullValue()))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void reversed_allowsReviewCase_andNeverLeaksStaleToken() throws Exception {
        postInvestigation(ALPHA, "ACC-1001", "REF-1004")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentOutcome").value("REVERSED"))
                .andExpect(jsonPath("$.eligibleCaseType").value("REVERSED_PAYMENT_REVIEW"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void notFound_allowsMissingPaymentCase() throws Exception {
        postInvestigation(ALPHA, "ACC-1001", "REF-9999")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentOutcome").value("NOT_FOUND"))
                .andExpect(jsonPath("$.action").value("CREATE_CASE"))
                .andExpect(jsonPath("$.eligibleCaseType").value("MISSING_PAYMENT"));
    }

    @Test
    void providerUnavailable_advisesRetry_andIsNeverReportedAsMissing() throws Exception {
        postInvestigation(ALPHA, "ACC-1001", "REF-1005")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentOutcome").value("PROVIDER_UNAVAILABLE"))
                .andExpect(jsonPath("$.action").value("RETRY_LATER"))
                .andExpect(jsonPath("$.eligibleCaseType").value(nullValue()));
    }

    @Test
    void sameReference_resolvesPerTenant() throws Exception {
        // REF-1001 is APPLIED for tenant-alpha / ACC-1001 and PENDING for tenant-bravo / ACC-2001
        postInvestigation(ALPHA, "ACC-1001", "REF-1001")
                .andExpect(jsonPath("$.paymentOutcome").value("APPLIED"));
        postInvestigation(BRAVO, "ACC-2001", "REF-1001")
                .andExpect(jsonPath("$.paymentOutcome").value("PENDING"));
    }

    @Test
    void otherTenantsAccount_isNotFound() throws Exception {
        postInvestigation(BRAVO, "ACC-1001", "REF-1001")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
        postInvestigation(ALPHA, "ACC-2001", "REF-1001")
                .andExpect(status().isNotFound());
    }

    @Test
    void otherTenantsPayment_isNotVisible() throws Exception {
        // REF-3001 belongs to tenant-bravo; tenant-alpha must not see it, even on its own account
        postInvestigation(ALPHA, "ACC-1001", "REF-3001")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentOutcome").value("NOT_FOUND"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void invalidBody_returnsFieldErrors() throws Exception {
        postInvestigation(ALPHA, "", "x")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors").isArray());
    }
}
