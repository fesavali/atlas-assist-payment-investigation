package com.atlas.assist;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

class AccountApiIntegrationTest extends ApiTestSupport {

    @Test
    void missingToken_isUnauthorized() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1001"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void unknownToken_isUnauthorized() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1001").header(HttpHeaders.AUTHORIZATION, "Bearer nope"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tenantCanReadOwnAccount_withMaskedPhone() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1001").header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("ACC-1001"))
                .andExpect(jsonPath("$.customerName").value("Amina Wanjiru"))
                .andExpect(jsonPath("$.maskedPhone").value("**********101"));
    }

    @Test
    void accountLookupIsCaseInsensitive() throws Exception {
        mvc.perform(get("/api/accounts/acc-1001").header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isOk());
    }

    @Test
    void otherTenantsAccount_looksNonExistent() throws Exception {
        mvc.perform(get("/api/accounts/ACC-1001").header(HttpHeaders.AUTHORIZATION, BRAVO))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
        mvc.perform(get("/api/accounts/ACC-2001").header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isNotFound());
    }

    @Test
    void malformedAccountNumber_isBadRequest() throws Exception {
        mvc.perform(get("/api/accounts/!!").header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }
}
