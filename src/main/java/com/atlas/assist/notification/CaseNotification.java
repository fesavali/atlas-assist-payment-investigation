package com.atlas.assist.notification;

import com.atlas.assist.domain.CaseType;
import java.util.UUID;

/** Deliberately minimal: no customer name, phone or notes leave the service. */
public record CaseNotification(UUID caseId, String tenantId, CaseType caseType) {
}
