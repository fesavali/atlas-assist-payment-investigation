package com.atlas.assist.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateCaseRequest(
        @NotNull(message = "investigationId is required")
        UUID investigationId,

        @Size(max = 500, message = "notes must be at most 500 characters")
        String notes) {
}
