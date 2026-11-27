package com.coditas.visitor.interview;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.coditas.visitor.audit.AuditService;
import com.coditas.visitor.candidate.Candidate;
import com.coditas.visitor.candidate.CandidateRepository;
import com.coditas.visitor.common.ApiException;
import com.coditas.visitor.common.TimeRange;
import com.coditas.visitor.config.AppProperties;
import com.coditas.visitor.interview.InterviewDtos.DaySummary;
import com.coditas.visitor.interview.InterviewDtos.InterviewResponse;
import com.coditas.visitor.interview.InterviewDtos.RescheduleRequest;
import com.coditas.visitor.interview.InterviewDtos.ScheduleRequest;
import com.coditas.visitor.jobrole.JobRole;
import com.coditas.visitor.jobrole.JobRoleRepository;
import com.coditas.visitor.mail.EmailService;
import com.coditas.visitor.mail.EmailTemplates;
import com.coditas.visitor.notification.NotificationService;
import com.coditas.visitor.notification.NotificationType;
import com.coditas.visitor.security.CurrentUser;
import com.coditas.visitor.user.AppUser;
import com.coditas.visitor.user.Role;
import com.coditas.visitor.user.UserRepository;

@Service
public class InterviewService {

    /** Statuses that block the interviewer's calendar. */
    private static final Set<InterviewStatus> ACTIVE =
            EnumSet.of(InterviewStatus.SCHEDULED, InterviewStatus.CHECKED_IN, InterviewStatus.OVERDUE);

    private final InterviewRepository interviews;
    private final CandidateRepository candidates;
    private final JobRoleRepository jobRoles;
    private final UserRepository users;
    private final NotificationService notifications;
    private final EmailService emailService;
    private final EmailTemplates templates;
    private final AuditService audit;
    private final ZoneId zone;

    public InterviewService(InterviewRepository interviews, CandidateRepository candidates, JobRoleRepository jobRoles,
                            UserRepository users, NotificationService notifications, EmailService emailService,
                            EmailTemplates templates, AuditService audit, AppProperties props) {
        this.interviews = interviews;
        this.candidates = candidates;
        this.jobRoles = jobRoles;
        this.users = users;
        this.notifications = notifications;
        this.emailService = emailService;
        this.templates = templates;
        this.audit = audit;
        this.zone = props.zoneId();
    }

    // ------------------------------------------------------------------ commands (TA)

    @Transactional
    public InterviewResponse schedule(ScheduleRequest req) {
        Candidate candidate = candidates.findById(req.candidateId()).orElseThrow(() -> ApiException.notFound("Candidate"));
        JobRole role = jobRoles.findById(req.jobRoleId()).orElseThrow(() -> ApiException.notFound("Job role"));
        if (!role.isActive()) {
            throw ApiException.badRequest("Job role '" + role.getTitle() + "' is inactive");
        }
        AppUser interviewer = activeInterviewer(req.interviewerId());

        Instant start = req.scheduledStart().toInstant();
        validateStart(start);
        Instant end = start.plus(Duration.ofMinutes(role.getSlotMinutes()));
        ensureInterviewerFree(interviewer, start, end, -1L);

        Interview interview = new Interview(nextCode(), candidate, role, interviewer, start, end,
                trim(req.location()), trim(req.notes()), newAccessToken(), users.getReferenceById(CurrentUser.id()));
        interview = interviews.save(interview);

        audit.log(CurrentUser.id(), "INTERVIEW_SCHEDULED", "INTERVIEW", interview.getId(),
                interview.getCode() + " candidate=" + candidate.getEmail() + " interviewer=" + interviewer.getEmail());
        if (req.sendInvite() == null || req.sendInvite()) {
            emailService.queue(templates.candidateInvite(interview, false));
        }
        notifications.notify(interviewer, interview, null, NotificationType.INFO,
                "New interview: " + candidate.getFullName(),
                role.getTitle() + " interview (" + interview.getCode() + ") has been scheduled with you.",
                templates.interviewerAssigned(interview, false));
        return InterviewResponse.from(interview);
    }

    @Transactional
    public InterviewResponse reschedule(Long id, RescheduleRequest req) {
        Interview interview = load(id);
        requireStatus(interview, InterviewStatus.SCHEDULED, "Only scheduled interviews can be rescheduled");

        AppUser previousInterviewer = interview.getInterviewer();
        AppUser interviewer = req.interviewerId() == null || req.interviewerId().equals(previousInterviewer.getId())
                ? previousInterviewer : activeInterviewer(req.interviewerId());

        Instant start = req.scheduledStart().toInstant();
        validateStart(start);
        Instant end = start.plus(Duration.ofMinutes(interview.getJobRole().getSlotMinutes()));
        ensureInterviewerFree(interviewer, start, end, interview.getId());

        interview.setScheduledStart(start);
        interview.setScheduledEnd(end);
        interview.setInterviewer(interviewer);
        if (req.location() != null) {
            interview.setLocation(trim(req.location()));
        }
        if (req.notes() != null) {
            interview.setNotes(trim(req.notes()));
        }

        audit.log(CurrentUser.id(), "INTERVIEW_RESCHEDULED", "INTERVIEW", id,
                interview.getCode() + " start=" + start + " interviewer=" + interviewer.getEmail());
        emailService.queue(templates.candidateInvite(interview, true));
        notifications.notify(interviewer, interview, null, NotificationType.INFO,
                "Interview rescheduled: " + interview.getCandidate().getFullName(),
                interview.getCode() + " has been rescheduled.", templates.interviewerAssigned(interview, true));
        if (interviewer != previousInterviewer) {
            notifications.notify(previousInterviewer, interview, null, NotificationType.INFO,
                    "Interview reassigned", interview.getCode() + " with " + interview.getCandidate().getFullName()
                            + " has been assigned to another interviewer.", null);
        }
        return InterviewResponse.from(interview);
    }

    @Transactional
    public InterviewResponse cancel(Long id, String reason) {
        Interview interview = load(id);
        requireStatus(interview, InterviewStatus.SCHEDULED, "Only scheduled interviews can be cancelled");
        interview.setStatus(InterviewStatus.CANCELLED);
        interview.setCancelReason(trim(reason));
        audit.log(CurrentUser.id(), "INTERVIEW_CANCELLED", "INTERVIEW", id, reason);
        emailService.queue(templates.candidateCancelled(interview));
        notifications.notify(interview.getInterviewer(), interview, null, NotificationType.INFO,
                "Interview cancelled", interview.getCode() + " with " + interview.getCandidate().getFullName()
                        + " has been cancelled.", null);
        return InterviewResponse.from(interview);
    }

    @Transactional
    public InterviewResponse markNoShow(Long id) {
        Interview interview = load(id);
        requireStatus(interview, InterviewStatus.SCHEDULED, "Only scheduled interviews can be marked as no-show");
        interview.setStatus(InterviewStatus.NO_SHOW);
        audit.log(CurrentUser.id(), "INTERVIEW_NO_SHOW", "INTERVIEW", id, null);
        notifications.notify(interview.getInterviewer(), interview, null, NotificationType.INFO,
                "Candidate did not show up", interview.getCandidate().getFullName() + " (" + interview.getCode()
                        + ") has been marked as no-show.", null);
        return InterviewResponse.from(interview);
    }

    @Transactional(readOnly = true)
    public void resendInvite(Long id) {
        Interview interview = load(id);
        requireStatus(interview, InterviewStatus.SCHEDULED, "Invites can only be sent for scheduled interviews");
        emailService.queue(templates.candidateInvite(interview, false));
    }

    // ------------------------------------------------------------------ queries

    /**
     * Lists interviews. With {@code q} it searches across all dates (code / candidate name, email, phone);
     * otherwise it returns interviews scheduled between {@code from} and {@code to} (inclusive, office time zone).
     * Interviewers only ever see their own interviews.
     */
    @Transactional(readOnly = true)
    public List<InterviewResponse> list(LocalDate from, LocalDate to, InterviewStatus status, Long interviewerId,
                                        String q) {
        Long onlyInterviewer = CurrentUser.is(Role.INTERVIEWER) ? CurrentUser.id() : interviewerId;
        List<Interview> found;
        if (q != null && !q.isBlank()) {
            found = interviews.search(q.trim(), PageRequest.of(0, 100));
        } else {
            LocalDate f = from != null ? from : LocalDate.now(zone);
            LocalDate t = to != null ? to : f;
            if (Duration.between(f.atStartOfDay(), t.atStartOfDay()).toDays() > 92) {
                throw ApiException.badRequest("Date range can be at most 3 months");
            }
            TimeRange range = TimeRange.ofDays(f, t, zone);
            found = onlyInterviewer != null
                    ? interviews.findByInterviewerIdAndScheduledStartGreaterThanEqualAndScheduledStartLessThanOrderByScheduledStartAsc(
                            onlyInterviewer, range.from(), range.to())
                    : interviews.findByScheduledStartGreaterThanEqualAndScheduledStartLessThanOrderByScheduledStartAsc(
                            range.from(), range.to());
        }
        Predicate<Interview> filter = i -> (status == null || i.getStatus() == status)
                && (onlyInterviewer == null || i.getInterviewer().getId().equals(onlyInterviewer));
        return found.stream().filter(filter).map(InterviewResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public InterviewResponse get(Long id) {
        Interview interview = load(id);
        assertCanView(interview);
        return InterviewResponse.from(interview);
    }

    @Transactional(readOnly = true)
    public InterviewResponse getByCode(String code) {
        Interview interview = interviews.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> ApiException.notFound("Interview with id " + code.trim()));
        assertCanView(interview);
        return InterviewResponse.from(interview);
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> forCandidate(Long candidateId) {
        return interviews.findByCandidateIdOrderByScheduledStartDesc(candidateId).stream()
                .map(InterviewResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DaySummary summary(LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now(zone);
        TimeRange range = TimeRange.ofDay(day, zone);
        List<Interview> list = interviews
                .findByScheduledStartGreaterThanEqualAndScheduledStartLessThanOrderByScheduledStartAsc(range.from(), range.to());
        long completedLate = list.stream().filter(i -> i.getStatus() == InterviewStatus.COMPLETED
                && i.getVisit() != null && i.getVisit().isExceededAllottedTime()).count();
        return new DaySummary(day.toString(), list.size(),
                count(list, InterviewStatus.SCHEDULED),
                count(list, InterviewStatus.CHECKED_IN) + count(list, InterviewStatus.OVERDUE),
                count(list, InterviewStatus.OVERDUE),
                count(list, InterviewStatus.COMPLETED), completedLate,
                count(list, InterviewStatus.CANCELLED),
                count(list, InterviewStatus.NO_SHOW));
    }

    // ------------------------------------------------------------------ helpers

    Interview load(Long id) {
        return interviews.findWithDetailsById(id).orElseThrow(() -> ApiException.notFound("Interview"));
    }

    private void assertCanView(Interview interview) {
        if (CurrentUser.is(Role.INTERVIEWER) && !interview.getInterviewer().getId().equals(CurrentUser.id())) {
            throw ApiException.forbidden("This interview is not assigned to you");
        }
    }

    /** Interviews can be taken by INTERVIEWER or TA users (e.g. HR rounds), never by reception. */
    private AppUser activeInterviewer(Long userId) {
        AppUser user = users.findById(userId).orElseThrow(() -> ApiException.notFound("Interviewer"));
        if (!user.isActive()) {
            throw ApiException.badRequest(user.getFullName() + " is inactive");
        }
        if (user.getRole() == Role.RECEPTION) {
            throw ApiException.badRequest("Reception staff cannot be assigned as interviewer");
        }
        return user;
    }

    private void validateStart(Instant start) {
        Instant startOfToday = LocalDate.now(zone).atStartOfDay(zone).toInstant();
        if (start.isBefore(startOfToday)) {
            throw ApiException.badRequest("Interview cannot be scheduled in the past");
        }
    }

    private void ensureInterviewerFree(AppUser interviewer, Instant start, Instant end, Long excludeId) {
        if (interviews.interviewerHasOverlap(interviewer.getId(), start, end, excludeId, ACTIVE)) {
            throw ApiException.conflict(interviewer.getFullName() + " already has an interview during this time slot");
        }
    }

    private static void requireStatus(Interview interview, InterviewStatus expected, String message) {
        if (interview.getStatus() != expected) {
            throw ApiException.conflict(message + " (current status: " + interview.getStatus() + ")");
        }
    }

    /** e.g. INT-2026-00042 */
    private String nextCode() {
        return "INT-%d-%05d".formatted(Year.now(zone).getValue(), interviews.nextCodeNumber());
    }

    private static String newAccessToken() {
        return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
    }

    private static long count(List<Interview> list, InterviewStatus status) {
        return list.stream().filter(i -> i.getStatus() == status).count();
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
