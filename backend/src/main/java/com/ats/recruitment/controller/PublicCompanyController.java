package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.CompanyRegistrationRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CompanyGovernanceResponse;
import com.ats.recruitment.service.SuperAdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public endpoint for submitting a company registration proposal for Super Admin review.
 * Does not create any user account or privileged access.
 */
@RestController
@RequestMapping("/api/v1/company-registrations")
public class PublicCompanyController {

    private final SuperAdminService superAdminService;

    public PublicCompanyController(SuperAdminService superAdminService) {
        this.superAdminService = superAdminService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CompanyGovernanceResponse>> registerCompanyProposal(
            @Valid @RequestBody CompanyRegistrationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Company registration submitted for Super Admin review",
                        superAdminService.submitCompanyRegistration(request)
                ));
    }
}
