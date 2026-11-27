package com.coditas.visitor.mail;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import com.coditas.visitor.config.AppProperties;
import com.coditas.visitor.interview.Interview;
import com.coditas.visitor.visit.Visit;

/** Builds the HTML emails. Must be called while the entities are still attached (inside a transaction). */
@Component
public class EmailTemplates {

    private final AppProperties props;
    private final DateTimeFormatter dateTime;
    private final DateTimeFormatter time;

    public EmailTemplates(AppProperties props) {
        this.props = props;
        this.dateTime = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy 'at' hh:mm a", Locale.ENGLISH).withZone(props.zoneId());
        this.time = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH).withZone(props.zoneId());
    }

    public String candidateLink(Interview i) {
        return props.frontendUrl() + "/candidate/" + i.getAccessToken();
    }

    /** Invitation (or updated invitation) to the candidate, with QR code of the interview id. */
    public EmailMessage candidateInvite(Interview i, boolean rescheduled) {
        String subject = (rescheduled ? "Updated: " : "") + "Interview for " + i.getJobRole().getTitle()
                + " - " + i.getCode();
        String body = """
                <p>Dear %s,</p>
                <p>%s</p>
                <table cellpadding="6" style="border-collapse:collapse">
                  <tr><td><b>Interview ID</b></td><td style="font-size:18px"><b>%s</b></td></tr>
                  <tr><td><b>Position</b></td><td>%s</td></tr>
                  <tr><td><b>Date &amp; time</b></td><td>%s</td></tr>
                  <tr><td><b>Duration</b></td><td>%d minutes</td></tr>
                  <tr><td><b>Location</b></td><td>%s</td></tr>
                </table>
                <p>Please show this QR code or your Interview ID at the reception desk, along with a government photo ID.
                   Reception will take your photo while checking you in.</p>
                <p><img src="cid:qr" alt="QR code %s" width="200" height="200"/></p>
                <p>You can view your interview details at any time here: <a href="%s">%s</a></p>
                <p>Best regards,<br/>Talent Acquisition Team</p>
                """.formatted(esc(i.getCandidate().getFullName()),
                rescheduled ? "Your interview has been <b>rescheduled</b>. Please find the updated details below."
                        : "We are pleased to invite you for an interview. Please find the details below.",
                esc(i.getCode()), esc(i.getJobRole().getTitle()), dateTime.format(i.getScheduledStart()),
                minutes(i.getScheduledStart(), i.getScheduledEnd()), esc(orDash(i.getLocation())),
                esc(i.getCode()), candidateLink(i), candidateLink(i));
        return new EmailMessage(i.getCandidate().getEmail(), subject, wrap(body), i.getCode());
    }

    public EmailMessage candidateCancelled(Interview i) {
        String body = """
                <p>Dear %s,</p>
                <p>Your interview <b>%s</b> for <b>%s</b> scheduled on %s has been <b>cancelled</b>.</p>
                %s
                <p>Our Talent Acquisition team will get in touch with you if it is rescheduled.</p>
                <p>Best regards,<br/>Talent Acquisition Team</p>
                """.formatted(esc(i.getCandidate().getFullName()), esc(i.getCode()), esc(i.getJobRole().getTitle()),
                dateTime.format(i.getScheduledStart()),
                i.getCancelReason() == null ? "" : "<p>Reason: " + esc(i.getCancelReason()) + "</p>");
        return new EmailMessage(i.getCandidate().getEmail(), "Interview cancelled - " + i.getCode(), wrap(body), null);
    }

    /** Lets the interviewer know an interview was assigned (or re-assigned) to them. */
    public EmailMessage interviewerAssigned(Interview i, boolean rescheduled) {
        String body = """
                <p>Hi %s,</p>
                <p>An interview has been %s for you.</p>
                <table cellpadding="6" style="border-collapse:collapse">
                  <tr><td><b>Interview ID</b></td><td>%s</td></tr>
                  <tr><td><b>Candidate</b></td><td>%s</td></tr>
                  <tr><td><b>Position</b></td><td>%s</td></tr>
                  <tr><td><b>When</b></td><td>%s (%d minutes)</td></tr>
                  <tr><td><b>Location</b></td><td>%s</td></tr>
                </table>
                <p>Talent Acquisition Team</p>
                """.formatted(esc(i.getInterviewer().getFullName()), rescheduled ? "rescheduled" : "scheduled",
                esc(i.getCode()), esc(i.getCandidate().getFullName()), esc(i.getJobRole().getTitle()),
                dateTime.format(i.getScheduledStart()), minutes(i.getScheduledStart(), i.getScheduledEnd()),
                esc(orDash(i.getLocation())));
        return new EmailMessage(i.getInterviewer().getEmail(),
                (rescheduled ? "Interview rescheduled: " : "Interview scheduled: ") + i.getCandidate().getFullName()
                        + " (" + i.getCode() + ")", wrap(body), null);
    }

    /** Sent to the interviewer when the candidate stays beyond the allotted time. */
    public EmailMessage overdueAlert(Visit v, boolean reminder, long overdueMinutes) {
        Interview i = v.getInterview();
        String subject = (reminder ? "REMINDER: " : "ACTION NEEDED: ") + i.getCandidate().getFullName()
                + " has exceeded the allotted interview time (" + i.getCode() + ")";
        String body = """
                <p>Hi %s,</p>
                <p style="color:#b00020"><b>The allotted time for this interview is over.</b>
                   Please ask the candidate to check out at the reception desk.</p>
                <table cellpadding="6" style="border-collapse:collapse">
                  <tr><td><b>Candidate</b></td><td>%s</td></tr>
                  <tr><td><b>Interview ID</b></td><td>%s</td></tr>
                  <tr><td><b>Position</b></td><td>%s</td></tr>
                  <tr><td><b>Checked in at</b></td><td>%s</td></tr>
                  <tr><td><b>Allotted time</b></td><td>%d minutes%s</td></tr>
                  <tr><td><b>Should have checked out by</b></td><td>%s</td></tr>
                  <tr><td><b>Overdue by</b></td><td>%d minutes</td></tr>
                </table>
                <p>If the interview genuinely needs more time, you can extend it from the application.</p>
                <p>Reception Team</p>
                """.formatted(esc(i.getInterviewer().getFullName()), esc(i.getCandidate().getFullName()),
                esc(i.getCode()), esc(i.getJobRole().getTitle()), time.format(v.getCheckInTime()),
                v.getAllottedMinutes(),
                v.getExtendedMinutes() > 0 ? " (+" + v.getExtendedMinutes() + " extended)" : "",
                time.format(v.getExpectedCheckOutTime()), overdueMinutes);
        return new EmailMessage(i.getInterviewer().getEmail(), subject, wrap(body), null);
    }

    private static String wrap(String inner) {
        return "<div style=\"font-family:Arial,Helvetica,sans-serif;font-size:14px;color:#222\">" + inner + "</div>";
    }

    private static long minutes(Instant start, Instant end) {
        return Duration.between(start, end).toMinutes();
    }

    private static String orDash(String s) {
        return s == null || s.isBlank() ? "-" : s;
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s);
    }
}
