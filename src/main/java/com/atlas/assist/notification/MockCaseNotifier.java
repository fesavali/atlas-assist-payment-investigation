package com.atlas.assist.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MockCaseNotifier implements CaseNotifier {

    private static final Logger log = LoggerFactory.getLogger(MockCaseNotifier.class);

    private final boolean simulateFailure;

    public MockCaseNotifier(@Value("${atlas.notifications.simulate-failure:false}") boolean simulateFailure) {
        this.simulateFailure = simulateFailure;
    }

    @Override
    public void notifyCaseCreated(CaseNotification notification) {
        if (simulateFailure) {
            throw new NotificationException("Simulated notification channel failure");
        }
        log.info("Notification sent caseId={} tenant={} type={}",
                notification.caseId(), notification.tenantId(), notification.caseType());
    }
}
