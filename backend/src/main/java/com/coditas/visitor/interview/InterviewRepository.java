package com.coditas.visitor.interview;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InterviewRepository extends JpaRepository<Interview, Long> {

    @EntityGraph(attributePaths = {"candidate", "jobRole", "interviewer", "visit"})
    Optional<Interview> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"candidate", "jobRole", "interviewer", "visit"})
    Optional<Interview> findByCodeIgnoreCase(String code);

    @EntityGraph(attributePaths = {"candidate", "jobRole", "interviewer", "visit"})
    Optional<Interview> findByAccessToken(String accessToken);

    @EntityGraph(attributePaths = {"candidate", "jobRole", "interviewer", "visit"})
    List<Interview> findByScheduledStartGreaterThanEqualAndScheduledStartLessThanOrderByScheduledStartAsc(
            Instant from, Instant to);

    @EntityGraph(attributePaths = {"candidate", "jobRole", "interviewer", "visit"})
    List<Interview> findByInterviewerIdAndScheduledStartGreaterThanEqualAndScheduledStartLessThanOrderByScheduledStartAsc(
            Long interviewerId, Instant from, Instant to);

    @EntityGraph(attributePaths = {"candidate", "jobRole", "interviewer", "visit"})
    List<Interview> findByCandidateIdOrderByScheduledStartDesc(Long candidateId);

    @EntityGraph(attributePaths = {"candidate", "jobRole", "interviewer", "visit"})
    @Query("""
            select i from Interview i
            where lower(i.code) like lower(concat('%', :q, '%'))
               or lower(i.candidate.fullName) like lower(concat('%', :q, '%'))
               or lower(i.candidate.email) like lower(concat('%', :q, '%'))
               or i.candidate.phone like concat('%', :q, '%')
            order by i.scheduledStart desc""")
    List<Interview> search(@Param("q") String q, Pageable page);

    /** True if the interviewer already has an active interview overlapping [start, end). */
    @Query("""
            select count(i) > 0 from Interview i
            where i.interviewer.id = :interviewerId
              and i.id <> :excludeId
              and i.status in :statuses
              and i.scheduledStart < :end
              and i.scheduledEnd > :start""")
    boolean interviewerHasOverlap(@Param("interviewerId") Long interviewerId, @Param("start") Instant start,
                                  @Param("end") Instant end, @Param("excludeId") Long excludeId,
                                  @Param("statuses") Collection<InterviewStatus> statuses);

    @Query(value = "select nextval('interview_code_seq')", nativeQuery = true)
    long nextCodeNumber();
}
