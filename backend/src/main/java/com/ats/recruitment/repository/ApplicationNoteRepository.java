package com.ats.recruitment.repository;

import com.ats.recruitment.entity.ApplicationNote;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationNoteRepository extends JpaRepository<ApplicationNote, Long> {

    @EntityGraph(attributePaths = {"authorUser"})
    List<ApplicationNote> findAllByApplicationIdOrderByCreatedAtDesc(Long applicationId);
}
