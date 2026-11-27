package com.coditas.visitor.interview;

import java.time.Instant;
import java.time.OffsetDateTime;

import com.coditas.visitor.candidate.Candidate;
import com.coditas.visitor.jobrole.JobRole;
import com.coditas.visitor.user.UserDtos.UserSummary;
import com.coditas.visitor.visit.Visit;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class InterviewDtos {

    private InterviewDtos() {}

    // ---------- Requests ----------

    public record ScheduleRequest(
            @NotNull Long candidateId,
            @NotNull Long jobRoleId,
            @NotNull Long interviewerId,
            @NotNull OffsetDateTime scheduledStart,
            @Size(max = 200) String location,
            @Size(max = 2000) String notes,
            /** Send the invite email to the candidate (default true). */
            Boolean sendInvite) {}

    public record RescheduleRequest(
            @NotNull OffsetDateTime scheduledStart,
            /** Optional: change the interviewer too. */
            Long interviewerId,
            @Size(max = 200) String location,
            @Size(max = 2000) String notes) {}

    public record CancelRequest(@Size(max = 500) String reason) {}

    // ---------- Responses ----------

    public record CandidateInfo(Long id, String fullName, String email, String phone) {
        static CandidateInfo from(Candidate c) {
            return new CandidateInfo(c.getId(), c.getFullName(), c.getEmail(), c.getPhone());
        }
    }

    public record JobRoleInfo(Long id, String title, String department, int slotMinutes) {
        static JobRoleInfo from(JobRole r) {
            return new JobRoleInfo(r.getId(), r.getTitle(), r.getDepartment(), r.getSlotMinutes());
        }
    }

    public record VisitInfo(Long id, Instant checkInTime, int allottedMinutes, int extendedMinutes,
                            Instant expectedCheckOutTime, Instant checkOutTime, Instant overdueSince,
                            boolean exceededAllottedTime) {
        static VisitInfo from(Visit v) {
            return v == null ? null : new VisitInfo(v.getId(), v.getCheckInTime(), v.getAllottedMinutes(),
                    v.getExtendedMinutes(), v.getExpectedCheckOutTime(), v.getCheckOutTime(), v.getOverdueSince(),
                    v.isExceededAllottedTime());
        }
    }

    public record InterviewResponse(Long id, String code, InterviewStatus status, Instant scheduledStart,
                                    Instant scheduledEnd, String location, String notes, String cancelReason,
                                    CandidateInfo candidate, JobRoleInfo jobRole, UserSummary interviewer,
                                    VisitInfo visit, Instant createdAt) {
        public static InterviewResponse from(Interview i) {
            return new InterviewResponse(i.getId(), i.getCode(), i.getStatus(), i.getScheduledStart(),
                    i.getScheduledEnd(), i.getLocation(), i.getNotes(), i.getCancelReason(),
                    CandidateInfo.from(i.getCandidate()), JobRoleInfo.from(i.getJobRole()),
                    UserSummary.from(i.getInterviewer()), VisitInfo.from(i.getVisit()), i.getCreatedAt());
        }
    }

    /** Counts for the TA / reception dashboard. */
    public record DaySummary(String date, long total, long scheduled, long inside, long overdue, long completed,
                             long completedLate, long cancelled, long noShow) {}
}
