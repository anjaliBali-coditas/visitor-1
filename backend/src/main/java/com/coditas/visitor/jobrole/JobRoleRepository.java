package com.coditas.visitor.jobrole;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JobRoleRepository extends JpaRepository<JobRole, Long> {

    List<JobRole> findAllByOrderByTitleAsc();

    List<JobRole> findByActiveTrueOrderByTitleAsc();

    boolean existsByTitleIgnoreCase(String title);
}
