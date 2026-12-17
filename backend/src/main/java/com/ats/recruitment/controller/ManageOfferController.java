package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.CreateOfferRequest;
import com.ats.recruitment.dto.request.OfferActionRequest;
import com.ats.recruitment.dto.request.UpdateOfferRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.StaffOfferResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.OfferService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Recruiter and Admin endpoints for creating, editing, sending, withdrawing, and expiring offers.
 */
@RestController
@RequestMapping("/api/v1/manage")
@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'ADMIN')")
public class ManageOfferController {

    private final OfferService offerService;

    public ManageOfferController(OfferService offerService) {
        this.offerService = offerService;
    }

    @GetMapping("/offers")
    public ResponseEntity<ApiResponse<List<StaffOfferResponse>>> listManagedOffers(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offers retrieved",
                offerService.listManagedOffers(currentUser)
        ));
    }

    @GetMapping("/applications/{applicationId}/offers")
    public ResponseEntity<ApiResponse<List<StaffOfferResponse>>> listApplicationOffers(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Application offers retrieved",
                offerService.listApplicationOffers(applicationId, currentUser)
        ));
    }

    @GetMapping("/offers/{offerId}")
    public ResponseEntity<ApiResponse<StaffOfferResponse>> getManagedOffer(
            @PathVariable Long offerId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offer details retrieved",
                offerService.getManagedOffer(offerId, currentUser)
        ));
    }

    @PostMapping("/offers")
    public ResponseEntity<ApiResponse<StaffOfferResponse>> createOffer(
            @Valid @RequestBody CreateOfferRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(
                        "Offer created",
                        offerService.createOffer(request, currentUser)
                ));
    }

    @PutMapping("/offers/{offerId}")
    public ResponseEntity<ApiResponse<StaffOfferResponse>> updateDraftOffer(
            @PathVariable Long offerId,
            @Valid @RequestBody UpdateOfferRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Draft offer updated",
                offerService.updateDraftOffer(offerId, request, currentUser)
        ));
    }

    @PostMapping("/offers/{offerId}/send")
    public ResponseEntity<ApiResponse<StaffOfferResponse>> sendOffer(
            @PathVariable Long offerId,
            @Valid @RequestBody(required = false) OfferActionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offer sent to candidate",
                offerService.sendOffer(offerId, request, currentUser)
        ));
    }

    @PostMapping("/offers/{offerId}/withdraw")
    public ResponseEntity<ApiResponse<StaffOfferResponse>> withdrawOffer(
            @PathVariable Long offerId,
            @Valid @RequestBody(required = false) OfferActionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offer withdrawn",
                offerService.withdrawOffer(offerId, request, currentUser)
        ));
    }

    @PostMapping("/offers/{offerId}/expire")
    public ResponseEntity<ApiResponse<StaffOfferResponse>> expireOffer(
            @PathVariable Long offerId,
            @Valid @RequestBody(required = false) OfferActionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offer marked as expired",
                offerService.expireOffer(offerId, request, currentUser)
        ));
    }
}
