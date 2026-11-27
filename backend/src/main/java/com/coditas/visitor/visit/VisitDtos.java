package com.coditas.visitor.visit;

import java.time.Instant;
import java.time.OffsetDateTime;

import org.springframework.format.annotation.DateTimeFormat;

import com.coditas.visitor.interview.Interview;
import com.coditas.visitor.interview.InterviewStatus;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class VisitDtos {

    private VisitDtos() {}

    /**
     * Check-in form, sent as multipart/form-data together with the {@code photo} file part.
     * checkInTime / allottedMinutes are optional: they default to "now" and the job role's slot.
     */
    public record CheckInForm(
            @NotBlank String interviewCode,
            @NotNull Boolean photoConsent,
            @Size(max = 40) String idProofType,
            @Size(max = 60) String idProofNumber,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime checkInTime,
            @Min(value = 5, message = "Minimum 5 minutes") @Max(value = 480, message = "Maximum 480 minutes") Integer allottedMinutes,
            @Size(max = 1000) String remarks) {}

    /** checkOutTime is optional and defaults to "now". */
    public record CheckOutRequest(OffsetDateTime checkOutTime, @Size(max = 1000) String remarks) {}

    /** Reception corrections of the recorded times. Only the provided fields are changed. */
    public record UpdateTimesRequest(
            OffsetDateTime checkInTime,
            OffsetDateTime checkOutTime,
            @Min(value = 5, message = "Minimum 5 minutes") @Max(value = 480, message = "Maximum 480 minutes") Integer allottedMinutes,
            @Size(max = 1000) String remarks) {}

    public record ExtendRequest(
            @NotNull @Min(value = 5, message = "Minimum 5 minutes") @Max(value = 120, message = "Maximum 120 minutes") Integer minutes) {}

    public record VisitResponse(
            Long id,
            Long interviewId,
            String interviewCode,
            InterviewStatus status,
            String candidateName,
            String candidateEmail,
            String candidatePhone,
            String jobRoleTitle,
            Long interviewerId,
            String interviewerName,
            String interviewerEmail,
            String interviewerPhone,
            String location,
            Instant scheduledStart,
            Instant checkInTime,
            int allottedMinutes,
            int extendedMinutes,
            Instant expectedCheckOutTime,
            Instant checkOutTime,
            Instant overdueSince,
            int reminderCount,
            Instant interviewerAcknowledgedAt,
            boolean exceededAllottedTime,
            boolean photoConsent,
            String idProofType,
            String idProofNumber,
            String remarks,
            String checkedInBy,
            String checkedOutBy) {

        public static VisitResponse from(Visit v) {
            Interview i = v.getInterview();
            return new VisitResponse(v.getId(), i.getId(), i.getCode(), i.getStatus(),
                    i.getCandidate().getFullName(), i.getCandidate().getEmail(), i.getCandidate().getPhone(),
                    i.getJobRole().getTitle(),
                    i.getInterviewer().getId(), i.getInterviewer().getFullName(), i.getInterviewer().getEmail(),
                    i.getInterviewer().getPhone(), i.getLocation(), i.getScheduledStart(),
                    v.getCheckInTime(), v.getAllottedMinutes(), v.getExtendedMinutes(), v.getExpectedCheckOutTime(),
                    v.getCheckOutTime(), v.getOverdueSince(), v.getReminderCount(), v.getInterviewerAcknowledgedAt(),
                    v.isExceededAllottedTime(), v.isPhotoConsent(), v.getIdProofType(), v.getIdProofNumber(),
                    v.getRemarks(),
                    v.getCheckedInBy() == null ? null : v.getCheckedInBy().getFullName(),
                    v.getCheckedOutBy() == null ? null : v.getCheckedOutBy().getFullName());
        }
    }
}
