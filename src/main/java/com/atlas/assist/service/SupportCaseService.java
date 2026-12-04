package com.atlas.assist.service;

import com.atlas.assist.domain.NotificationStatus;
import com.atlas.assist.domain.PaymentInvestigation;
import com.atlas.assist.domain.SupportCase;
import com.atlas.assist.error.ApiException;
import com.atlas.assist.notification.CaseNotification;
import com.atlas.assist.notification.CaseNotifier;
import com.atlas.assist.repository.PaymentInvestigationRepository;
import com.atlas.assist.repository.SupportCaseRepository;
import com.atlas.assist.util.Inputs;
import com.atlas.assist.web.dto.CreateCaseRequest;
import com.atlas.assist.web.dto.PageResponse;
import com.atlas.assist.web.dto.SupportCaseResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class SupportCaseService {

    private static final Logger log = LoggerFactory.getLogger(SupportCaseService.class);

    public record CreateResult(SupportCaseResponse body, boolean created) {
    }

    private final PaymentInvestigationRepository investigations;
    private final SupportCaseRepository cases;
    private final CaseNotifier notifier;
    private final TransactionTemplate tx;

    public SupportCaseService(PaymentInvestigationRepository investigations,
                              SupportCaseRepository cases,
                              CaseNotifier notifier,
                              PlatformTransactionManager transactionManager) {
        this.investigations = investigations;
        this.cases = cases;
        this.notifier = notifier;
        this.tx = new TransactionTemplate(transactionManager);
    }

    /**
     * Idempotent create. The unique constraints in the database are the source of truth, so two
     * concurrent requests cannot both win; the loser re-reads and replays the winner's case.
     * Not @Transactional as a whole: the insert commits first, then notification runs outside it.
     */
    public CreateResult create(String tenantId, String rawIdempotencyKey, CreateCaseRequest request) {
        String key = Inputs.idempotencyKey(rawIdempotencyKey);
        String notes = normalizeNotes(request.notes());
        String hash = requestHash(request.investigationId(), notes);

        Optional<SupportCase> existing = cases.findByTenantIdAndIdempotencyKey(tenantId, key);
        if (existing.isPresent()) {
            return replay(existing.get(), hash);
        }

        PaymentInvestigation investigation = investigations
                .findByIdAndTenantId(request.investigationId(), tenantId)
                .orElseThrow(() -> ApiException.notFound("INVESTIGATION_NOT_FOUND", "Investigation not found"));

        if (investigation.getEligibleCaseType() == null) {
            throw ApiException.unprocessable("NOT_ELIGIBLE",
                    "This investigation is not eligible for a support case (outcome: "
                            + investigation.getPaymentOutcome() + ")");
        }

        SupportCase created;
        try {
            created = tx.execute(status ->
                    cases.saveAndFlush(new SupportCase(tenantId, investigation, notes, key, hash)));
        } catch (DataIntegrityViolationException e) {
            return resolveRace(tenantId, key, hash, investigation.getId());
        }

        NotificationStatus notification = notifyAfterCommit(created);
        created.markNotification(notification);
        log.info("Case created id={} tenant={} type={} notification={}",
                created.getId(), tenantId, created.getCaseType(), notification);
        return new CreateResult(SupportCaseResponse.from(created), true);
    }

    public SupportCaseResponse get(String tenantId, UUID id) {
        return cases.findByIdAndTenantId(id, tenantId)
                .map(SupportCaseResponse::from)
                .orElseThrow(() -> ApiException.notFound("CASE_NOT_FOUND", "Support case not found"));
    }

    public PageResponse<SupportCaseResponse> list(String tenantId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<SupportCaseResponse> result = cases.findByTenantId(tenantId, pageRequest)
                .map(SupportCaseResponse::from);
        return PageResponse.from(result);
    }

    private CreateResult replay(SupportCase existing, String hash) {
        if (!existing.getRequestHash().equals(hash)) {
            throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED",
                    "This Idempotency-Key was already used with a different request payload");
        }
        return new CreateResult(SupportCaseResponse.from(existing), false);
    }

    private CreateResult resolveRace(String tenantId, String key, String hash, UUID investigationId) {
        Optional<SupportCase> byKey = cases.findByTenantIdAndIdempotencyKey(tenantId, key);
        if (byKey.isPresent()) {
            return replay(byKey.get(), hash);
        }
        if (cases.findByTenantIdAndInvestigationId(tenantId, investigationId).isPresent()) {
            throw ApiException.conflict("CASE_ALREADY_EXISTS",
                    "A support case already exists for this investigation");
        }
        throw new IllegalStateException("Constraint violation not explained by a known unique key");
    }

    /** A failing notification never fails or rolls back the case; the status records what happened. */
    private NotificationStatus notifyAfterCommit(SupportCase created) {
        NotificationStatus status;
        try {
            notifier.notifyCaseCreated(
                    new CaseNotification(created.getId(), created.getTenantId(), created.getCaseType()));
            status = NotificationStatus.SENT;
        } catch (RuntimeException e) {
            log.warn("Case notification failed caseId={} reason={}", created.getId(), e.getClass().getSimpleName());
            status = NotificationStatus.FAILED;
        }
        persistNotificationStatus(created, status);
        return status;
    }

    private void persistNotificationStatus(SupportCase created, NotificationStatus status) {
        try {
            tx.executeWithoutResult(s ->
                    cases.updateNotificationStatus(created.getId(), created.getTenantId(), status));
        } catch (RuntimeException e) {
            log.warn("Could not persist notification status caseId={}", created.getId());
        }
    }

    private static String normalizeNotes(String notes) {
        if (notes == null) {
            return null;
        }
        String trimmed = notes.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String requestHash(UUID investigationId, String notes) {
        String canonical = investigationId + "\n" + (notes == null ? "" : notes);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
