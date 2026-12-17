package com.ats.recruitment.repository;

import com.ats.recruitment.entity.CompanyAdmin;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyAdminRepository extends JpaRepository<CompanyAdmin, Long> {

    @EntityGraph(attributePaths = {"company", "user"})
    Optional<CompanyAdmin> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "company"})
    List<CompanyAdmin> findAllByCompanyId(Long companyId);
}
