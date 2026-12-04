package com.atlas.assist.web;

import com.atlas.assist.error.ApiException;
import com.atlas.assist.security.TenantContext;
import com.atlas.assist.service.SupportCaseService;
import com.atlas.assist.web.dto.CreateCaseRequest;
import com.atlas.assist.web.dto.PageResponse;
import com.atlas.assist.web.dto.SupportCaseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support-cases")
@Tag(name = "Support cases")
public class SupportCaseController {

    private static final int MAX_PAGE_SIZE = 100;

    private final SupportCaseService service;

    public SupportCaseController(SupportCaseService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Create a case from an eligible investigation",
            description = "201 on first creation. A retry with the same Idempotency-Key and payload returns 200 with the "
                    + "same case. The same key with a different payload returns 409.")
    public ResponseEntity<SupportCaseResponse> create(
            @Parameter(description = "Client-generated key, 8-64 chars (letters, digits, '.', '_', '-')", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateCaseRequest request) {
        SupportCaseService.CreateResult result =
                service.create(TenantContext.require(), idempotencyKey, request);
        ResponseEntity.BodyBuilder builder;
        if (result.created()) {
            builder = ResponseEntity.status(HttpStatus.CREATED)
                    .location(URI.create("/api/support-cases/" + result.body().id()));
        } else {
            builder = ResponseEntity.ok().header("Idempotent-Replayed", "true");
        }
        return builder.body(result.body());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Retrieve a case (own tenant only; other tenants get 404)")
    public SupportCaseResponse get(@PathVariable UUID id) {
        return service.get(TenantContext.require(), id);
    }

    @GetMapping
    @Operation(summary = "List cases, newest first, with pagination")
    public PageResponse<SupportCaseResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw ApiException.badRequest("INVALID_PAGINATION",
                    "page must be >= 0 and size must be between 1 and " + MAX_PAGE_SIZE);
        }
        return service.list(TenantContext.require(), page, size);
    }
}
