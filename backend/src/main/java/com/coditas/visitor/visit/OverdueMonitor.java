package com.coditas.visitor.visit;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.coditas.visitor.config.AppProperties;
import com.coditas.visitor.interview.Interview;
import com.coditas.visitor.interview.InterviewStatus;
import com.coditas.visitor.mail.EmailTemplates;
import com.coditas.visitor.notification.NotificationService;
import com.coditas.visitor.notification.NotificationType;
import com.coditas.visitor.user.AppUser;
import com.coditas.visitor.user.Role;
import com.coditas.visitor.user.UserRepository;

/**
 * Runs every 30 seconds (app.overdue.check-interval-ms):
 * <ol>
 *   <li>Candidates whose allotted time has run out are marked OVERDUE and the interviewer is alerted
 *       in the app and by email. Reception sees it in the app.</li>
 *   <li>While still not checked out, the interviewer is reminded every 10 minutes
 *       (app.overdue.reminder-interval-minutes). From the 3rd alert the TA team is also told.</li>
 * </ol>
 */
@Component
public class OverdueMonitor {

    private static final Logger log = LoggerFactory.getLogger(OverdueMonitor.class);
    static final int ESCALATE_TO_TA_AT = 3;

    private final VisitRepository visits;
    private final UserRepository users;
    private final NotificationService notifications;
    private final EmailTemplates templates;
    private final Duration reminderInterval;
    private final TransactionTemplate tx;

    public OverdueMonitor(VisitRepository visits, UserRepository users, NotificationService notifications,
                          EmailTemplates templates, AppProperties props, TransactionTemplate tx) {
        this.visits = visits;
        this.users = users;
        this.notifications = notifications;
        this.templates = templates;
        this.reminderInterval = Duration.ofMinutes(props.overdue().reminderIntervalMinutes());
        this.tx = tx;
    }

    @Scheduled(fixedDelayString = "${app.overdue.check-interval-ms:30000}", initialDelay = 10000)
    public void scheduledRun() {
        try {
            // run() is called on "this", which bypasses the @Transactional proxy. Without an explicit
            // transaction the status/reminder changes below are never saved (open-in-view is off),
            // so the same alert would be re-sent on every cycle.
            tx.executeWithoutResult(status -> run(Instant.now()));
        } catch (Exception e) {
            log.error("Overdue check failed", e);
        }
    }

    /** Returns the number of alerts raised (first alerts + reminders). */
    @Transactional
    public int run(Instant now) {
        int alerts = 0;

        for (Visit v : visits.findOpenPastDue(InterviewStatus.CHECKED_IN, now)) {
            Interview i = v.getInterview();
            i.setStatus(InterviewStatus.OVERDUE);
            v.setOverdueSince(v.getExpectedCheckOutTime());
            v.setReminderCount(1);
            v.setLastReminderAt(now);
            alertInterviewer(v, NotificationType.OVERDUE, now);
            for (AppUser r : users.findByRoleAndActiveTrue(Role.RECEPTION)) {
                notifications.notify(r, i, v, NotificationType.OVERDUE,
                        "Time over: " + i.getCandidate().getFullName(),
                        i.getCandidate().getFullName() + " (" + i.getCode() + ") has exceeded the allotted time. "
                                + "Interviewer " + i.getInterviewer().getFullName() + " has been notified.", null);
            }
            alerts++;
        }

        for (Visit v : visits.findNeedingReminder(InterviewStatus.OVERDUE, now.minus(reminderInterval))) {
            v.setReminderCount(v.getReminderCount() + 1);
            v.setLastReminderAt(now);
            alertInterviewer(v, NotificationType.REMINDER, now);
            if (v.getReminderCount() == ESCALATE_TO_TA_AT) {
                Interview i = v.getInterview();
                for (AppUser ta : users.findByRoleAndActiveTrue(Role.TA)) {
                    notifications.notify(ta, i, v, NotificationType.REMINDER,
                            "Escalation: " + i.getCandidate().getFullName() + " still not checked out",
                            i.getCandidate().getFullName() + " (" + i.getCode() + ") is " + overdueMinutes(v, now)
                                    + " minutes over the allotted time. Interviewer: "
                                    + i.getInterviewer().getFullName() + ".", null);
                }
            }
            alerts++;
        }

        if (alerts > 0) {
            log.info("Overdue monitor raised {} alert(s)", alerts);
        }
        return alerts;
    }

    private void alertInterviewer(Visit v, NotificationType type, Instant now) {
        Interview i = v.getInterview();
        long mins = overdueMinutes(v, now);
        boolean reminder = type == NotificationType.REMINDER;
        notifications.notify(i.getInterviewer(), i, v, type,
                (reminder ? "Reminder: " : "Time over: ") + i.getCandidate().getFullName() + " should check out",
                "The allotted time for " + i.getCandidate().getFullName() + " (" + i.getCode() + ") ended "
                        + mins + " minute(s) ago. Please ask the candidate to check out at the reception.",
                templates.overdueAlert(v, reminder, mins));
    }

    private static long overdueMinutes(Visit v, Instant now) {
        return Math.max(0, Duration.between(v.getExpectedCheckOutTime(), now).toMinutes());
    }
}
