package com.ats.recruitment.repository;

import com.ats.recruitment.entity.CompanyInvitation;
import com.ats.recruitment.entity.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyInvitationRepository extends JpaRepository<CompanyInvitation, Long> {

    List<CompanyInvitation> findAllByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Optional<CompanyInvitation> findByIdAndCompanyId(Long id, Long companyId);

    Optional<CompanyInvitation> findByToken(String token);

    Optional<CompanyInvitation> findFirstByCompanyIdAndEmailIgnoreCaseAndStatus(
            Long companyId,
            String email,
            InvitationStatus status
    );
}
