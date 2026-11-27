package com.coditas.visitor.candidate;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CandidateRepository extends JpaRepository<Candidate, Long> {

    @Query("""
            select c from Candidate c
            where lower(c.fullName) like lower(concat('%', :q, '%'))
               or lower(c.email) like lower(concat('%', :q, '%'))
               or c.phone like concat('%', :q, '%')
            order by c.createdAt desc""")
    List<Candidate> search(@Param("q") String q, Pageable page);

    List<Candidate> findAllByOrderByCreatedAtDesc(Pageable page);

    boolean existsByEmailIgnoreCase(String email);
}
