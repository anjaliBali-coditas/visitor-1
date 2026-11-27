package com.coditas.visitor.visit;

import java.time.Duration;
import java.time.Instant;

import com.coditas.visitor.common.BaseEntity;
import com.coditas.visitor.interview.Interview;
import com.coditas.visitor.user.AppUser;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/** Reception desk record of a candidate's physical visit: photo, check-in, allotted time, check-out. */
@Entity
@Table(name = "visits")
public class Visit extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "interview_id", unique = true)
    private Interview interview;

    @Column(nullable = false, length = 300)
    private String photoPath;

    @Column(nullable = false)
    private boolean photoConsent;

    @Column(length = 40)
    private String idProofType;

    @Column(length = 60)
    private String idProofNumber;

    @Column(nullable = false)
    private Instant checkInTime;

    @Column(nullable = false)
    private Integer allottedMinutes;

    @Column(nullable = false)
    private Integer extendedMinutes = 0;

    @Column(nullable = false)
    private Instant expectedCheckOutTime;

    private Instant checkOutTime;

    private Instant overdueSince;

    @Column(nullable = false)
    private Integer reminderCount = 0;

    private Instant lastReminderAt;

    private Instant interviewerAcknowledgedAt;

    @Column(nullable = false)
    private boolean exceededAllottedTime;

    @Column(length = 1000)
    private String remarks;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "checked_in_by")
    private AppUser checkedInBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "checked_out_by")
    private AppUser checkedOutBy;

    protected Visit() {}

    public Visit(Interview interview, String photoPath, boolean photoConsent, String idProofType, String idProofNumber,
                 Instant checkInTime, int allottedMinutes, String remarks, AppUser checkedInBy) {
        this.interview = interview;
        this.photoPath = photoPath;
        this.photoConsent = photoConsent;
        this.idProofType = idProofType;
        this.idProofNumber = idProofNumber;
        this.checkInTime = checkInTime;
        this.allottedMinutes = allottedMinutes;
        this.remarks = remarks;
        this.checkedInBy = checkedInBy;
        recalculateExpectedCheckOut();
    }

    /** expected check-out = check-in + allotted + extensions. */
    public void recalculateExpectedCheckOut() {
        this.expectedCheckOutTime = checkInTime.plus(Duration.ofMinutes((long) allottedMinutes + extendedMinutes));
    }

    public boolean isOpen() {
        return checkOutTime == null;
    }

    public Interview getInterview() { return interview; }
    public String getPhotoPath() { return photoPath; }
    public void setPhotoPath(String photoPath) { this.photoPath = photoPath; }
    public boolean isPhotoConsent() { return photoConsent; }
    public String getIdProofType() { return idProofType; }
    public String getIdProofNumber() { return idProofNumber; }
    public Instant getCheckInTime() { return checkInTime; }
    public void setCheckInTime(Instant checkInTime) { this.checkInTime = checkInTime; }
    public int getAllottedMinutes() { return allottedMinutes; }
    public void setAllottedMinutes(int allottedMinutes) { this.allottedMinutes = allottedMinutes; }
    public int getExtendedMinutes() { return extendedMinutes; }
    public void setExtendedMinutes(int extendedMinutes) { this.extendedMinutes = extendedMinutes; }
    public Instant getExpectedCheckOutTime() { return expectedCheckOutTime; }
    public Instant getCheckOutTime() { return checkOutTime; }
    public void setCheckOutTime(Instant checkOutTime) { this.checkOutTime = checkOutTime; }
    public Instant getOverdueSince() { return overdueSince; }
    public void setOverdueSince(Instant overdueSince) { this.overdueSince = overdueSince; }
    public int getReminderCount() { return reminderCount; }
    public void setReminderCount(int reminderCount) { this.reminderCount = reminderCount; }
    public Instant getLastReminderAt() { return lastReminderAt; }
    public void setLastReminderAt(Instant lastReminderAt) { this.lastReminderAt = lastReminderAt; }
    public Instant getInterviewerAcknowledgedAt() { return interviewerAcknowledgedAt; }
    public void setInterviewerAcknowledgedAt(Instant t) { this.interviewerAcknowledgedAt = t; }
    public boolean isExceededAllottedTime() { return exceededAllottedTime; }
    public void setExceededAllottedTime(boolean exceededAllottedTime) { this.exceededAllottedTime = exceededAllottedTime; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public AppUser getCheckedInBy() { return checkedInBy; }
    public AppUser getCheckedOutBy() { return checkedOutBy; }
    public void setCheckedOutBy(AppUser checkedOutBy) { this.checkedOutBy = checkedOutBy; }
}
