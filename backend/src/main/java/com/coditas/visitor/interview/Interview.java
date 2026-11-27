package com.coditas.visitor.interview;

import java.time.Instant;

import com.coditas.visitor.candidate.Candidate;
import com.coditas.visitor.common.BaseEntity;
import com.coditas.visitor.jobrole.JobRole;
import com.coditas.visitor.user.AppUser;
import com.coditas.visitor.visit.Visit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** An interview slot scheduled by TA for a candidate. */
@Entity
@Table(name = "interviews")
public class Interview extends BaseEntity {

    /** Human-friendly id shared with candidate and reception, e.g. INT-2026-00042. */
    @Column(name = "interview_code", nullable = false, unique = true, length = 20)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_id")
    private Candidate candidate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_role_id")
    private JobRole jobRole;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interviewer_id")
    private AppUser interviewer;

    @Column(nullable = false)
    private Instant scheduledStart;

    @Column(nullable = false)
    private Instant scheduledEnd;

    @Column(length = 200)
    private String location;

    @Column(length = 2000)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InterviewStatus status = InterviewStatus.SCHEDULED;

    /** Secret token used in the candidate's personal link. */
    @Column(nullable = false, unique = true, length = 64)
    private String accessToken;

    @Column(length = 500)
    private String cancelReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private AppUser createdBy;

    @OneToOne(mappedBy = "interview", fetch = FetchType.LAZY)
    private Visit visit;

    protected Interview() {}

    public Interview(String code, Candidate candidate, JobRole jobRole, AppUser interviewer, Instant scheduledStart,
                     Instant scheduledEnd, String location, String notes, String accessToken, AppUser createdBy) {
        this.code = code;
        this.candidate = candidate;
        this.jobRole = jobRole;
        this.interviewer = interviewer;
        this.scheduledStart = scheduledStart;
        this.scheduledEnd = scheduledEnd;
        this.location = location;
        this.notes = notes;
        this.accessToken = accessToken;
        this.createdBy = createdBy;
    }

    public String getCode() { return code; }
    public Candidate getCandidate() { return candidate; }
    public JobRole getJobRole() { return jobRole; }
    public AppUser getInterviewer() { return interviewer; }
    public void setInterviewer(AppUser interviewer) { this.interviewer = interviewer; }
    public Instant getScheduledStart() { return scheduledStart; }
    public void setScheduledStart(Instant scheduledStart) { this.scheduledStart = scheduledStart; }
    public Instant getScheduledEnd() { return scheduledEnd; }
    public void setScheduledEnd(Instant scheduledEnd) { this.scheduledEnd = scheduledEnd; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public InterviewStatus getStatus() { return status; }
    public void setStatus(InterviewStatus status) { this.status = status; }
    public String getAccessToken() { return accessToken; }
    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public AppUser getCreatedBy() { return createdBy; }
    public Visit getVisit() { return visit; }
    public void setVisit(Visit visit) { this.visit = visit; }
}
