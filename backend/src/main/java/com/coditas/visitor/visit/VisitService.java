package com.coditas.visitor.visit;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.coditas.visitor.audit.AuditService;
import com.coditas.visitor.common.ApiException;
import com.coditas.visitor.common.TimeRange;
import com.coditas.visitor.config.AppProperties;
import com.coditas.visitor.interview.Interview;
import com.coditas.visitor.interview.InterviewRepository;
import com.coditas.visitor.interview.InterviewStatus;
import com.coditas.visitor.notification.NotificationService;
import com.coditas.visitor.notification.NotificationType;
import com.coditas.visitor.security.CurrentUser;
import com.coditas.visitor.user.AppUser;
import com.coditas.visitor.user.Role;
import com.coditas.visitor.user.UserRepository;
import com.coditas.visitor.visit.VisitDtos.CheckInForm;
import com.coditas.visitor.visit.VisitDtos.CheckOutRequest;
import com.coditas.visitor.visit.VisitDtos.UpdateTimesRequest;
import com.coditas.visitor.visit.VisitDtos.VisitResponse;

/** Reception desk operations: check-in, check-out, time corrections, extensions. */
@Service
public class VisitService {

    /** Tolerance for clocks: a manually entered time may be at most this far in the future. */
    private static final Duration CLOCK_SKEW = Duration.ofMinutes(2);

    private final VisitRepository visits;
    private final InterviewRepository interviews;
    private final UserRepository users;
    private final PhotoStorageService photos;
    private final NotificationService notifications;
    private final AuditService audit;
    private final ZoneId zone;

    public VisitService(VisitRepository visits, InterviewRepository interviews, UserRepository users,
                        PhotoStorageService photos, NotificationService notifications, AuditService audit,
                        AppProperties props) {
        this.visits = visits;
        this.interviews = interviews;
        this.users = users;
        this.photos = photos;
        this.notifications = notifications;
        this.audit = audit;
        this.zone = props.zoneId();
    }

    // ------------------------------------------------------------------ check-in

    @Transactional
    public VisitResponse checkIn(CheckInForm form, MultipartFile photo) {
        Interview interview = interviews.findByCodeIgnoreCase(form.interviewCode().trim())
                .orElseThrow(() -> ApiException.notFound("Interview with id " + form.interviewCode().trim()));

        switch (interview.getStatus()) {
            case SCHEDULED -> { }
            case CHECKED_IN, OVERDUE -> throw ApiException.conflict("Candidate is already checked in");
            case COMPLETED -> throw ApiException.conflict("This interview is already completed");
            case CANCELLED -> throw ApiException.conflict("This interview was cancelled. Please contact the TA team.");
            case NO_SHOW -> throw ApiException.conflict("This interview was marked as no-show. Please contact the TA team.");
        }
        if (visits.existsByInterviewId(interview.getId())) {
            throw ApiException.conflict("Candidate is already checked in");
        }
        LocalDate scheduledDay = LocalDate.ofInstant(interview.getScheduledStart(), zone);
        LocalDate today = LocalDate.now(zone);
        if (!scheduledDay.equals(today)) {
            throw ApiException.badRequest("This interview is scheduled for " + scheduledDay
                    + ", not today. Please ask the TA team to reschedule it.");
        }
        if (!Boolean.TRUE.equals(form.photoConsent())) {
            throw ApiException.badRequest("Candidate's consent is required before taking the photo");
        }

        Instant now = Instant.now();
        Instant checkIn = form.checkInTime() != null ? form.checkInTime().toInstant() : now;
        notInFuture(checkIn, now, "Check-in time");
        if (checkIn.isBefore(today.atStartOfDay(zone).toInstant())) {
            throw ApiException.badRequest("Check-in time must be today");
        }
        int allotted = form.allottedMinutes() != null ? form.allottedMinutes() : interview.getJobRole().getSlotMinutes();

        String photoPath = photos.store(photo, interview.getCode());
        AppUser receptionist = users.getReferenceById(CurrentUser.id());
        Visit visit = visits.save(new Visit(interview, photoPath, true, trim(form.idProofType()),
                trim(form.idProofNumber()), checkIn, allotted, trim(form.remarks()), receptionist));
        interview.setVisit(visit);
        interview.setStatus(InterviewStatus.CHECKED_IN);

        audit.log(CurrentUser.id(), "CHECK_IN", "VISIT", visit.getId(),
                interview.getCode() + " at " + checkIn + " allotted=" + allotted + "m");
        notifications.notify(interview.getInterviewer(), interview, visit, NotificationType.INFO,
                "Candidate arrived: " + interview.getCandidate().getFullName(),
                interview.getCandidate().getFullName() + " (" + interview.getCode() + ") has checked in at reception. "
                        + "Allotted time: " + allotted + " minutes.", null);
        return VisitResponse.from(visit);
    }

    // ------------------------------------------------------------------ check-out

    @Transactional
    public VisitResponse checkOut(Long visitId, CheckOutRequest req) {
        Visit visit = load(visitId);
        if (!visit.isOpen()) {
            throw ApiException.conflict("Candidate is already checked out");
        }
        Instant now = Instant.now();
        Instant checkOut = req != null && req.checkOutTime() != null ? req.checkOutTime().toInstant() : now;
        notInFuture(checkOut, now, "Check-out time");
        if (checkOut.isBefore(visit.getCheckInTime())) {
            throw ApiException.badRequest("Check-out time cannot be before check-in time");
        }
        boolean wasOverdue = visit.getInterview().getStatus() == InterviewStatus.OVERDUE;
        close(visit, checkOut);
        if (req != null && req.remarks() != null && !req.remarks().isBlank()) {
            visit.setRemarks(req.remarks().trim());
        }
        audit.log(CurrentUser.id(), "CHECK_OUT", "VISIT", visitId, visit.getInterview().getCode() + " at " + checkOut
                + (visit.isExceededAllottedTime() ? " (exceeded allotted time)" : ""));
        if (wasOverdue) {
            Interview i = visit.getInterview();
            notifications.notify(i.getInterviewer(), i, visit, NotificationType.INFO,
                    "Candidate checked out", i.getCandidate().getFullName() + " (" + i.getCode()
                            + ") has now checked out. Thank you.", null);
        }
        return VisitResponse.from(visit);
    }

    // ------------------------------------------------------------------ corrections / extensions

    /** Reception manually corrects check-in / check-out time or allotted minutes. */
    @Transactional
    public VisitResponse updateTimes(Long visitId, UpdateTimesRequest req) {
        Visit visit = load(visitId);
        Instant now = Instant.now();
        String before = describe(visit);

        if (req.checkInTime() != null) {
            Instant in = req.checkInTime().toInstant();
            notInFuture(in, now, "Check-in time");
            visit.setCheckInTime(in);
        }
        if (req.allottedMinutes() != null) {
            visit.setAllottedMinutes(req.allottedMinutes());
        }
        visit.recalculateExpectedCheckOut();
        if (req.remarks() != null) {
            visit.setRemarks(trim(req.remarks()));
        }

        Instant out = req.checkOutTime() != null ? req.checkOutTime().toInstant() : visit.getCheckOutTime();
        if (out != null) {
            notInFuture(out, now, "Check-out time");
            if (out.isBefore(visit.getCheckInTime())) {
                throw ApiException.badRequest("Check-out time cannot be before check-in time");
            }
            close(visit, out);
        } else {
            refreshOpenStatus(visit, now);
        }

        audit.log(CurrentUser.id(), "VISIT_TIMES_EDITED", "VISIT", visitId, before + " -> " + describe(visit));
        return VisitResponse.from(visit);
    }

    /** Gives the candidate more time. Allowed for reception and for the interview's own interviewer. */
    @Transactional
    public VisitResponse extend(Long visitId, int minutes) {
        Visit visit = load(visitId);
        Interview interview = visit.getInterview();
        boolean byInterviewer = !CurrentUser.is(Role.RECEPTION);
        if (byInterviewer) {
            assertAssignedInterviewer(visit);
        }
        if (!visit.isOpen()) {
            throw ApiException.conflict("Candidate has already checked out");
        }
        visit.setExtendedMinutes(visit.getExtendedMinutes() + minutes);
        visit.recalculateExpectedCheckOut();
        refreshOpenStatus(visit, Instant.now());

        audit.log(CurrentUser.id(), "VISIT_EXTENDED", "VISIT", visitId, "+" + minutes + "m, expected out "
                + visit.getExpectedCheckOutTime());
        String msg = interview.getCandidate().getFullName() + " (" + interview.getCode() + ") was given "
                + minutes + " more minutes.";
        if (byInterviewer) {
            notifyReception(interview, visit, NotificationType.INFO, "Interview extended by interviewer", msg);
        } else {
            notifications.notify(interview.getInterviewer(), interview, visit, NotificationType.INFO,
                    "Interview time extended", msg, null);
        }
        return VisitResponse.from(visit);
    }

    /** Interviewer confirms they saw the overrun alert; resets the reminder timer. */
    @Transactional
    public VisitResponse acknowledge(Long visitId) {
        Visit visit = load(visitId);
        assertAssignedInterviewer(visit);
        if (!visit.isOpen()) {
            throw ApiException.conflict("Candidate has already checked out");
        }
        Instant now = Instant.now();
        visit.setInterviewerAcknowledgedAt(now);
        visit.setLastReminderAt(now);
        Interview i = visit.getInterview();
        audit.log(CurrentUser.id(), "OVERDUE_ACKNOWLEDGED", "VISIT", visitId, null);
        notifyReception(i, visit, NotificationType.INFO, "Interviewer acknowledged",
                i.getInterviewer().getFullName() + " acknowledged the alert. " + i.getCandidate().getFullName()
                        + " (" + i.getCode() + ") will come to the reception to check out.");
        return VisitResponse.from(visit);
    }

    // ------------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public List<VisitResponse> active() {
        return visits.findByCheckOutTimeIsNullOrderByExpectedCheckOutTimeAsc().stream()
                .map(VisitResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<VisitResponse> history(LocalDate from, LocalDate to) {
        LocalDate f = from != null ? from : LocalDate.now(zone);
        LocalDate t = to != null ? to : f;
        TimeRange range = TimeRange.ofDays(f, t, zone);
        return visits.findByCheckInTimeGreaterThanEqualAndCheckInTimeLessThanOrderByCheckInTimeDesc(range.from(), range.to())
                .stream().map(VisitResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public VisitResponse get(Long visitId) {
        Visit visit = load(visitId);
        assertCanView(visit);
        return VisitResponse.from(visit);
    }

    @Transactional(readOnly = true)
    public PhotoFile photo(Long visitId) {
        Visit visit = load(visitId);
        assertCanView(visit);
        Path path = photos.resolve(visit.getPhotoPath());
        if (!Files.exists(path)) {
            throw ApiException.notFound("Photo");
        }
        return new PhotoFile(new FileSystemResource(path), PhotoStorageService.contentType(visit.getPhotoPath()));
    }

    public record PhotoFile(Resource resource, String contentType) {}

    // ------------------------------------------------------------------ helpers

    private Visit load(Long id) {
        return visits.findWithDetailsById(id).orElseThrow(() -> ApiException.notFound("Visit"));
    }

    private void close(Visit visit, Instant checkOut) {
        visit.setCheckOutTime(checkOut);
        visit.setExceededAllottedTime(checkOut.isAfter(visit.getExpectedCheckOutTime()));
        if (visit.getCheckedOutBy() == null) {
            visit.setCheckedOutBy(users.getReferenceById(CurrentUser.id()));
        }
        visit.getInterview().setStatus(InterviewStatus.COMPLETED);
    }

    /**
     * For a visit that is still open: if the (new) expected check-out time is in the future the candidate is back
     * within time; otherwise the overdue monitor will flag it on its next run.
     */
    private void refreshOpenStatus(Visit visit, Instant now) {
        Interview interview = visit.getInterview();
        if (visit.getExpectedCheckOutTime().isAfter(now)) {
            interview.setStatus(InterviewStatus.CHECKED_IN);
            visit.setOverdueSince(null);
            visit.setLastReminderAt(null);
            visit.setInterviewerAcknowledgedAt(null);
        } else if (interview.getStatus() != InterviewStatus.OVERDUE) {
            interview.setStatus(InterviewStatus.CHECKED_IN);
        }
    }

    private void notifyReception(Interview interview, Visit visit, NotificationType type, String title, String msg) {
        for (AppUser receptionist : users.findByRoleAndActiveTrue(Role.RECEPTION)) {
            notifications.notify(receptionist, interview, visit, type, title, msg, null);
        }
    }

    private void assertAssignedInterviewer(Visit visit) {
        if (!visit.getInterview().getInterviewer().getId().equals(CurrentUser.id())) {
            throw ApiException.forbidden("Only the assigned interviewer can do this");
        }
    }

    private void assertCanView(Visit visit) {
        if (CurrentUser.is(Role.INTERVIEWER)) {
            assertAssignedInterviewer(visit);
        }
    }

    private static void notInFuture(Instant t, Instant now, String label) {
        if (t.isAfter(now.plus(CLOCK_SKEW))) {
            throw ApiException.badRequest(label + " cannot be in the future");
        }
    }

    private static String describe(Visit v) {
        return "in=" + v.getCheckInTime() + " allotted=" + v.getAllottedMinutes() + "m+" + v.getExtendedMinutes()
                + "m out=" + v.getCheckOutTime();
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
