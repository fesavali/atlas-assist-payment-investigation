package com.atlas.assist.notification;

public interface CaseNotifier {

    /** @throws NotificationException when the downstream channel fails */
    void notifyCaseCreated(CaseNotification notification);
}
