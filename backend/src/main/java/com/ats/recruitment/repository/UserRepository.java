package com.ats.recruitment.repository;

import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByUsernameIgnoreCase(String username);

    Optional<User> findByEmailIgnoreCaseOrUsernameIgnoreCase(String email, String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByRole(Role role);

    boolean existsByRoleIn(List<Role> roles);

    long countByRoleAndActiveTrue(Role role);

    long countByRoleInAndActiveTrue(List<Role> roles);

    List<User> findAllByOrderByCreatedAtDesc();

    List<User> findAllByRoleInAndActiveTrueOrderByFullNameAsc(List<Role> roles);
}
