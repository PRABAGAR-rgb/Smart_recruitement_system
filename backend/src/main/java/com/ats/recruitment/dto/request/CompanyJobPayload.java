package com.ats.recruitment.dto.request;

import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.SalaryPeriod;
import com.ats.recruitment.entity.WorkMode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Shared contract for Company Admin create and update job payloads.
 */
public interface CompanyJobPayload {
    String title();
    String department();
    String jobCategory();
    EmploymentType employmentType();
    WorkMode workMode();
    String description();
    String responsibilities();
    List<String> requiredSkills();
    List<String> preferredSkills();
    String educationalQualification();
    String experienceLevel();
    Integer minExperience();
    Integer maxExperience();
    BigDecimal minSalary();
    BigDecimal maxSalary();
    SalaryPeriod salaryPeriod();
    String currency();
    Boolean salaryNegotiable();
    String location();
    String country();
    String state();
    String city();
    String officeLocation();
    Integer vacancies();
    LocalDate applicationDeadline();
    String hiringManager();
    List<Long> assignedRecruiterIds();
    List<Long> assignedInterviewerIds();
    String interviewRounds();
    String screeningCriteria();
}
