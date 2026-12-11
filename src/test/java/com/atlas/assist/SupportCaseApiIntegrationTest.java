package com.atlas.assist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.atlas.assist.notification.CaseNotifier;
import com.atlas.assist.notification.NotificationException;
import com.atlas.assist.repository.PaymentInvestigationRepository;
import com.atlas.assist.repository.SupportCaseRepository;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.web.servlet.MvcResult;

class SupportCaseApiIntegrationTest extends ApiTestSupport {

    @MockBean
    CaseNotifier notifier;

    @Autowired
    SupportCaseRepository cases;

    @Autowired
    PaymentInvestigationRepository investigations;

    @Autowired
    @Qualifier("notificationExecutor")
    ThreadPoolTaskExecutor notificationExecutor;

    @BeforeEach
    void cleanDatabase() {
        cases.deleteAll();
        investigations.deleteAll();
    }

    /** Let in-flight async notifications finish so they cannot leak into the next test's mock. */
    @AfterEach
    void drainNotifications() {
        await().atMost(5, TimeUnit.SECONDS).until(() ->
                notificationExecutor.getThreadPoolExecutor().getQueue().isEmpty()
                        && notificationExecutor.getActiveCount() == 0);
    }

    private void awaitNotificationStatus(String caseId, String expected) {
        await().atMost(5, TimeUnit.SECONDS).untilAsserted(() ->
                mvc.perform(get("/api/support-cases/" + caseId).header(HttpHeaders.AUTHORIZATION, ALPHA))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.notificationStatus").value(expected)));
    }

    // ---- creation and idempotency -------------------------------------------------------------

    @Test
    void createsCaseFromEligibleInvestigation() throws Exception {
        UUID inv = investigationId(ALPHA, "ACC-1001", "REF-1002");

        String body = createCase(ALPHA, "key-create-0001", inv, "Customer paid at 10:02")
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.caseType").value("TOKEN_MISSING_REVIEW"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.accountNumber").value("ACC-1001"))
                // the notification is sent asynchronously, so the response always says PENDING
                .andExpect(jsonPath("$.notificationStatus").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        awaitNotificationStatus(json.readTree(body).get("id").asText(), "SENT");
    }

    @Test
    void retryWithSameKeyAndPayload_returnsSameCase() throws Exception {
        UUID inv = investigationId(ALPHA, "ACC-1001", "REF-9999");

        String first = createCase(ALPHA, "key-retry-0001", inv, "note")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String second = createCase(ALPHA, "key-retry-0001", inv, "note")
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andReturn().getResponse().getContentAsString();

        assertThat(json.readTree(second).get("id")).isEqualTo(json.readTree(first).get("id"));
        assertThat(cases.count()).isEqualTo(1);
        verify(notifier, after(500).times(1)).notifyCaseCreated(any());
    }

    @Test
    void sameKeyWithChangedPayload_isConflict() throws Exception {
        UUID inv = investigationId(ALPHA, "ACC-1001", "REF-1002");
        createCase(ALPHA, "key-changed-001", inv, "first").andExpect(status().isCreated());

        createCase(ALPHA, "key-changed-001", inv, "second")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));

        UUID otherInv = investigationId(ALPHA, "ACC-1001", "REF-1004");
        createCase(ALPHA, "key-changed-001", otherInv, "first")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        assertThat(cases.count()).isEqualTo(1);
    }

    @Test
    void differentKeyForSameInvestigation_isConflict() throws Exception {
        UUID inv = investigationId(ALPHA, "ACC-1001", "REF-1002");
        createCase(ALPHA, "key-first-0001", inv, null).andExpect(status().isCreated());

        createCase(ALPHA, "key-second-001", inv, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CASE_ALREADY_EXISTS"));
        assertThat(cases.count()).isEqualTo(1);
    }

    @Test
    void concurrentRetries_createExactlyOneCase() throws Exception {
        UUID inv = investigationId(ALPHA, "ACC-1001", "REF-1002");
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<MvcResult>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            Callable<MvcResult> task = () -> {
                gate.await();
                return createCase(ALPHA, "key-concurrent-1", inv, "same payload").andReturn();
            };
            futures.add(pool.submit(task));
        }
        gate.countDown();

        Set<String> ids = new HashSet<>();
        int created = 0;
        for (Future<MvcResult> future : futures) {
            MvcResult result = future.get(30, TimeUnit.SECONDS);
            int httpStatus = result.getResponse().getStatus();
            assertThat(httpStatus).isIn(200, 201);
            if (httpStatus == 201) {
                created++;
            }
            ids.add(json.readTree(result.getResponse().getContentAsString()).get("id").asText());
        }
        pool.shutdown();

        assertThat(created).isEqualTo(1);
        assertThat(ids).hasSize(1);
        assertThat(cases.count()).isEqualTo(1);
        verify(notifier, after(500).times(1)).notifyCaseCreated(any());
    }

    // ---- eligibility and validation -----------------------------------------------------------

    @ParameterizedTest
    @CsvSource({"REF-1001", "REF-1003", "REF-1005"})
    void ineligibleInvestigations_cannotCreateCases(String reference) throws Exception {
        // token returned / pending / provider unavailable
        UUID inv = investigationId(ALPHA, "ACC-1001", reference);

        createCase(ALPHA, "key-ineligible-1", inv, null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NOT_ELIGIBLE"));
        assertThat(cases.count()).isZero();
    }

    @Test
    void unknownInvestigation_isNotFound() throws Exception {
        createCase(ALPHA, "key-unknown-0001", UUID.randomUUID(), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVESTIGATION_NOT_FOUND"));
    }

    @Test
    void missingIdempotencyKey_isBadRequest() throws Exception {
        UUID inv = investigationId(ALPHA, "ACC-1001", "REF-1002");
        createCase(ALPHA, null, inv, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));
    }

    @Test
    void missingInvestigationId_isValidationError() throws Exception {
        createCase(ALPHA, "key-validation-1", null, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    // ---- tenant isolation ---------------------------------------------------------------------

    @Test
    void tenantsCannotReadOrCreateAgainstEachOthersData() throws Exception {
        UUID alphaInv = investigationId(ALPHA, "ACC-1001", "REF-1002");
        String created = createCase(ALPHA, "key-isolation-01", alphaInv, null)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String caseId = json.readTree(created).get("id").asText();

        mvc.perform(get("/api/support-cases/" + caseId).header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isOk());
        mvc.perform(get("/api/support-cases/" + caseId).header(HttpHeaders.AUTHORIZATION, BRAVO))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CASE_NOT_FOUND"));

        createCase(BRAVO, "key-isolation-02", alphaInv, null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVESTIGATION_NOT_FOUND"));

        mvc.perform(get("/api/support-cases").header(HttpHeaders.AUTHORIZATION, BRAVO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void idempotencyKeysAreScopedPerTenant() throws Exception {
        UUID alphaInv = investigationId(ALPHA, "ACC-1001", "REF-1002");
        UUID bravoInv = investigationId(BRAVO, "ACC-2002", "REF-3002");

        createCase(ALPHA, "shared-key-0001", alphaInv, null).andExpect(status().isCreated());
        createCase(BRAVO, "shared-key-0001", bravoInv, null).andExpect(status().isCreated());
        assertThat(cases.count()).isEqualTo(2);
    }

    // ---- notification failure -----------------------------------------------------------------

    @Test
    void notificationFailure_doesNotLoseTheCase() throws Exception {
        doThrow(new NotificationException("channel down")).when(notifier).notifyCaseCreated(any());
        UUID inv = investigationId(ALPHA, "ACC-1001", "REF-9999");

        String body = createCase(ALPHA, "key-notify-fail-1", inv, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationStatus").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        String caseId = json.readTree(body).get("id").asText();

        // the failure surfaces later, on the stored case, and never affects the request
        awaitNotificationStatus(caseId, "FAILED");
        assertThat(cases.count()).isEqualTo(1);

        // a retry replays the stored case and does not re-trigger the notification
        createCase(ALPHA, "key-notify-fail-1", inv, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationStatus").value("FAILED"));
        verify(notifier, after(300).times(1)).notifyCaseCreated(any());
    }

    // ---- retrieval and pagination -------------------------------------------------------------

    @Test
    void listsCasesWithPagination_newestFirst() throws Exception {
        for (int i = 0; i < 5; i++) {
            UUID inv = investigationId(ALPHA, "ACC-1001", "REF-9" + (100 + i));
            createCase(ALPHA, "key-page-000" + i, inv, null).andExpect(status().isCreated());
        }

        mvc.perform(get("/api/support-cases?page=0&size=2").header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));
        mvc.perform(get("/api/support-cases?page=2&size=2").header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(jsonPath("$.content.length()").value(1));

        String firstPage = mvc.perform(get("/api/support-cases?page=0&size=5")
                        .header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andReturn().getResponse().getContentAsString();
        JsonNode content = json.readTree(firstPage).get("content");
        for (int i = 1; i < content.size(); i++) {
            String newer = content.get(i - 1).get("createdAt").asText();
            String older = content.get(i).get("createdAt").asText();
            assertThat(newer.compareTo(older)).isGreaterThanOrEqualTo(0);
        }
    }

    @Test
    void invalidPagination_isBadRequest() throws Exception {
        mvc.perform(get("/api/support-cases?size=0").header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PAGINATION"));
        mvc.perform(get("/api/support-cases?size=101").header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/support-cases?page=-1").header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownCaseId_isNotFound() throws Exception {
        mvc.perform(get("/api/support-cases/" + UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, ALPHA))
                .andExpect(status().isNotFound());
    }
}