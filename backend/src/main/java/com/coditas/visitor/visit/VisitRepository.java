package com.coditas.visitor.visit;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.coditas.visitor.interview.InterviewStatus;

public interface VisitRepository extends JpaRepository<Visit, Long> {

    @EntityGraph(attributePaths = {"interview", "interview.candidate", "interview.jobRole", "interview.interviewer",
            "checkedInBy", "checkedOutBy"})
    Optional<Visit> findWithDetailsById(Long id);

    /** Everyone currently inside the office, the ones due out first. */
    @EntityGraph(attributePaths = {"interview", "interview.candidate", "interview.jobRole", "interview.interviewer",
            "checkedInBy", "checkedOutBy"})
    List<Visit> findByCheckOutTimeIsNullOrderByExpectedCheckOutTimeAsc();

    @EntityGraph(attributePaths = {"interview", "interview.candidate", "interview.jobRole", "interview.interviewer",
            "checkedInBy", "checkedOutBy"})
    List<Visit> findByCheckInTimeGreaterThanEqualAndCheckInTimeLessThanOrderByCheckInTimeDesc(Instant from, Instant to);

    boolean existsByInterviewId(Long interviewId);

    /** Open visits whose allotted time has just run out and which are not yet flagged. */
    @Query("""
            select v from Visit v
              join fetch v.interview i join fetch i.candidate join fetch i.jobRole join fetch i.interviewer
            where v.checkOutTime is null and i.status = :status and v.expectedCheckOutTime <= :now""")
    List<Visit> findOpenPastDue(@Param("status") InterviewStatus status, @Param("now") Instant now);

    /** Overdue visits whose last reminder is older than the cutoff. */
    @Query("""
            select v from Visit v
              join fetch v.interview i join fetch i.candidate join fetch i.jobRole join fetch i.interviewer
            where v.checkOutTime is null and i.status = :status
              and (v.lastReminderAt is null or v.lastReminderAt <= :cutoff)""")
    List<Visit> findNeedingReminder(@Param("status") InterviewStatus status, @Param("cutoff") Instant cutoff);
}
