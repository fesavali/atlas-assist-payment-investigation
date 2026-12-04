package com.atlas.assist;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiTestSupport {

    static final String ALPHA = "Bearer atlas-demo-token-alpha";
    static final String BRAVO = "Bearer atlas-demo-token-bravo";

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    ResultActions postInvestigation(String auth, String account, String reference) throws Exception {
        Map<String, String> body = Map.of("accountNumber", account, "paymentReference", reference);
        return mvc.perform(post("/api/payment-investigations")
                .header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    JsonNode investigate(String auth, String account, String reference) throws Exception {
        String body = postInvestigation(auth, account, reference)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body);
    }

    UUID investigationId(String auth, String account, String reference) throws Exception {
        return UUID.fromString(investigate(auth, account, reference).get("investigationId").asText());
    }

    ResultActions createCase(String auth, String idempotencyKey, UUID investigationId, String notes)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("investigationId", investigationId == null ? null : investigationId.toString());
        if (notes != null) {
            body.put("notes", notes);
        }
        MockHttpServletRequestBuilder request = post("/api/support-cases")
                .header(HttpHeaders.AUTHORIZATION, auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body));
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        return mvc.perform(request);
    }
}
