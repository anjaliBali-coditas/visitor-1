package com.coditas.visitor.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<AppUser> findAllByOrderByFullNameAsc();

    List<AppUser> findByRoleOrderByFullNameAsc(Role role);

    List<AppUser> findByRoleAndActiveTrue(Role role);
}
