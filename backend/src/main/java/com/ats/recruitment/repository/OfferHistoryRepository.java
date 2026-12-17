package com.ats.recruitment.repository;

import com.ats.recruitment.entity.OfferHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OfferHistoryRepository extends JpaRepository<OfferHistory, Long> {

    @EntityGraph(attributePaths = {"changedByUser"})
    List<OfferHistory> findAllByOfferIdOrderByChangedAtDesc(Long offerId);
}
