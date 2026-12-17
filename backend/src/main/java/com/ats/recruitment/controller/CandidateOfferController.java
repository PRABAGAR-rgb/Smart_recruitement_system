package com.ats.recruitment.controller;

import com.ats.recruitment.dto.request.OfferActionRequest;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.CandidateOfferResponse;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.OfferService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Candidate endpoints for viewing personal job offers and accepting or declining them.
 */
@RestController
@RequestMapping("/api/v1/candidate/offers")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateOfferController {

    private final OfferService offerService;

    public CandidateOfferController(OfferService offerService) {
        this.offerService = offerService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<CandidateOfferResponse>>> listMyOffers(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offers retrieved",
                offerService.listCandidateOffers(currentUser.getId())
        ));
    }

    @GetMapping("/{offerId}")
    public ResponseEntity<ApiResponse<CandidateOfferResponse>> getMyOffer(
            @PathVariable Long offerId,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offer details retrieved",
                offerService.getCandidateOffer(offerId, currentUser.getId())
        ));
    }

    @PostMapping("/{offerId}/accept")
    public ResponseEntity<ApiResponse<CandidateOfferResponse>> acceptOffer(
            @PathVariable Long offerId,
            @Valid @RequestBody(required = false) OfferActionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offer accepted",
                offerService.acceptOffer(offerId, request, currentUser.getId())
        ));
    }

    @PostMapping("/{offerId}/decline")
    public ResponseEntity<ApiResponse<CandidateOfferResponse>> declineOffer(
            @PathVariable Long offerId,
            @Valid @RequestBody(required = false) OfferActionRequest request,
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Offer declined",
                offerService.declineOffer(offerId, request, currentUser.getId())
        ));
    }
}
