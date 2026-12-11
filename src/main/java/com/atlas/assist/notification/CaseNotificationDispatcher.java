package com.atlas.assist.notification;

import com.atlas.assist.domain.CaseType;
import com.atlas.assist.domain.NotificationStatus;
import com.atlas.assist.repository.SupportCaseRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sends the case notification off the request thread and records the outcome.
 * Must be called from another bean so the @Async proxy applies. It never throws:
 * a failure becomes notification_status = FAILED, and the case itself is untouched.
 */
@Component
public class CaseNotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(CaseNotificationDispatcher.class);

    private final CaseNotifier notifier;
    private final SupportCaseRepository cases;
    private final TransactionTemplate tx;

    public CaseNotificationDispatcher(CaseNotifier notifier,
                                      SupportCaseRepository cases,
                                      PlatformTransactionManager transactionManager) {
        this.notifier = notifier;
        this.cases = cases;
        this.tx = new TransactionTemplate(transactionManager);
    }

    @Async("notificationExecutor")
    public void dispatch(UUID caseId, String tenantId, CaseType caseType) {
        NotificationStatus status;
        try {
            notifier.notifyCaseCreated(new CaseNotification(caseId, tenantId, caseType));
            status = NotificationStatus.SENT;
        } catch (RuntimeException e) {
            log.warn("Case notification failed caseId={} reason={}", caseId, e.getClass().getSimpleName());
            status = NotificationStatus.FAILED;
        }
        persist(caseId, tenantId, status);
    }

    private void persist(UUID caseId, String tenantId, NotificationStatus status) {
        try {
            tx.executeWithoutResult(s -> cases.updateNotificationStatus(caseId, tenantId, status));
        } catch (RuntimeException e) {
            log.warn("Could not persist notification status caseId={} status={}", caseId, status);
        }
    }
}