package com.coditas.visitor.notification;

public enum NotificationType {
    /** First alert: candidate has exceeded the allotted time. */
    OVERDUE,
    /** Repeated alert while the candidate is still not checked out. */
    REMINDER,
    /** General information (interview assigned, rescheduled, cancelled...). */
    INFO
}
