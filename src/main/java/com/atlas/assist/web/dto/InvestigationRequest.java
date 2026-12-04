package com.atlas.assist.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record InvestigationRequest(
        @NotBlank(message = "accountNumber is required")
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9-]{2,31}$",
                message = "accountNumber must be 3-32 letters, digits or hyphens")
        String accountNumber,

        @NotBlank(message = "paymentReference is required")
        @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9-]{2,39}$",
                message = "paymentReference must be 3-40 letters, digits or hyphens")
        String paymentReference) {
}
