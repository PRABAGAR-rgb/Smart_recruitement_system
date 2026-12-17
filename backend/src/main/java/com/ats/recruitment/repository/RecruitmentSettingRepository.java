package com.ats.recruitment.repository;

import com.ats.recruitment.entity.RecruitmentSetting;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecruitmentSettingRepository extends JpaRepository<RecruitmentSetting, String> {

    @EntityGraph(attributePaths = {"updatedByUser"})
    List<RecruitmentSetting> findAllBy();
}
