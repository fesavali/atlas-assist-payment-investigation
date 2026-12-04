package com.atlas.assist.web;

import com.atlas.assist.security.TenantContext;
import com.atlas.assist.service.InvestigationService;
import com.atlas.assist.web.dto.InvestigationRequest;
import com.atlas.assist.web.dto.InvestigationResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payment-investigations")
@Tag(name = "Payment investigations")
public class InvestigationController {

    private final InvestigationService service;

    public InvestigationController(InvestigationService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Investigate a payment reference for an account using the mock provider",
            description = "Provider downtime returns 200 with action RETRY_LATER; it is never reported as a missing payment.")
    public InvestigationResponse investigate(@Valid @RequestBody InvestigationRequest request) {
        return service.investigate(TenantContext.require(), request);
    }
}
