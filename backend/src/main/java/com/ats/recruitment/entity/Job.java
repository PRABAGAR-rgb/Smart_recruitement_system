package com.ats.recruitment.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Job opening entity mapped to {@code jobs}.
 */
@Entity
@Table(name = "jobs")
public class Job extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recruiter_id")
    private Recruiter recruiter;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String responsibilities;

    @Column(columnDefinition = "TEXT")
    private String benefits;

    @Column(columnDefinition = "TEXT")
    private String qualifications;

    @Column(length = 100)
    private String department;

    @Column(name = "job_category", length = 100)
    private String jobCategory;

    @Column(nullable = false, length = 150)
    private String location;

    @Column(length = 100)
    private String country;

    @Column(length = 100)
    private String state;

    @Column(length = 100)
    private String city;

    @Column(name = "office_location", length = 255)
    private String officeLocation;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false,
            columnDefinition = "ENUM('FULL_TIME', 'PART_TIME', 'INTERNSHIP', 'CONTRACT')")
    private EmploymentType employmentType = EmploymentType.FULL_TIME;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_mode", nullable = false,
            columnDefinition = "ENUM('ONSITE', 'REMOTE', 'HYBRID')")
    private WorkMode workMode = WorkMode.ONSITE;

    @Column(name = "min_salary", precision = 12, scale = 2)
    private BigDecimal minSalary;

    @Column(name = "max_salary", precision = 12, scale = 2)
    private BigDecimal maxSalary;

    @Enumerated(EnumType.STRING)
    @Column(name = "salary_period", nullable = false, length = 20)
    private SalaryPeriod salaryPeriod = SalaryPeriod.ANNUAL;

    @Column(nullable = false, length = 10)
    private String currency = "USD";

    @Column(name = "salary_negotiable", nullable = false)
    private boolean salaryNegotiable = false;

    @Column(name = "educational_qualification", length = 255)
    private String educationalQualification;

    @Column(name = "experience_level", length = 60)
    private String experienceLevel;

    @Column(name = "min_experience", nullable = false)
    private Integer minExperience = 0;

    @Column(name = "max_experience")
    private Integer maxExperience;

    @Column(nullable = false)
    private Integer vacancies = 1;

    @Column(name = "hiring_manager", length = 150)
    private String hiringManager;

    @Column(name = "assigned_recruiter_ids", length = 500)
    private String assignedRecruiterIds;

    @Column(name = "assigned_interviewer_ids", length = 500)
    private String assignedInterviewerIds;

    @Column(name = "interview_rounds", columnDefinition = "TEXT")
    private String interviewRounds;

    @Column(name = "screening_criteria", columnDefinition = "TEXT")
    private String screeningCriteria;

    @Column(name = "screening_questions", columnDefinition = "TEXT")
    private String screeningQuestions;

    @Column(name = "required_documents", length = 500)
    private String requiredDocuments;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false,
            columnDefinition = "ENUM('DRAFT', 'PENDING_APPROVAL', 'CHANGES_REQUESTED', 'OPEN', 'PAUSED', 'FILLED', 'CLOSED', 'ARCHIVED')")
    private JobStatus status = JobStatus.OPEN;

    @Column(name = "submitted_for_approval_at")
    private LocalDateTime submittedForApprovalAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitted_by_user_id")
    private User submittedByUser;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedByUser;

    @Column(name = "review_decision", length = 30)
    private String reviewDecision;

    @Column(name = "review_comments", columnDefinition = "TEXT")
    private String reviewComments;

    @Column(name = "opening_date")
    private LocalDate openingDate;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "application_deadline")
    private LocalDate applicationDeadline;

    @Column(nullable = false)
    private boolean reported = false;

    @Column(name = "report_reason", length = 500)
    private String reportReason;

    @Column(name = "reported_at")
    private LocalDateTime reportedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "moderation_status", nullable = false,
            columnDefinition = "ENUM('CLEAR', 'FLAGGED', 'HIDDEN_BY_ADMIN')")
    private JobModerationStatus moderationStatus = JobModerationStatus.CLEAR;

    @Column(name = "moderation_note", length = 500)
    private String moderationNote;

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<JobSkill> jobSkills = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public Recruiter getRecruiter() {
        return recruiter;
    }

    public void setRecruiter(Recruiter recruiter) {
        this.recruiter = recruiter;
    }

    public Company getCompany() {
        return company;
    }

    public void setCompany(Company company) {
        this.company = company;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public EmploymentType getEmploymentType() {
        return employmentType;
    }

    public void setEmploymentType(EmploymentType employmentType) {
        this.employmentType = employmentType;
    }

    public WorkMode getWorkMode() {
        return workMode;
    }

    public void setWorkMode(WorkMode workMode) {
        this.workMode = workMode;
    }

    public BigDecimal getMinSalary() {
        return minSalary;
    }

    public void setMinSalary(BigDecimal minSalary) {
        this.minSalary = minSalary;
    }

    public BigDecimal getMaxSalary() {
        return maxSalary;
    }

    public void setMaxSalary(BigDecimal maxSalary) {
        this.maxSalary = maxSalary;
    }

    public Integer getMinExperience() {
        return minExperience;
    }

    public void setMinExperience(Integer minExperience) {
        this.minExperience = minExperience;
    }

    public JobStatus getStatus() {
        return status;
    }

    public void setStatus(JobStatus status) {
        this.status = status;
    }

    public LocalDate getApplicationDeadline() {
        return applicationDeadline;
    }

    public void setApplicationDeadline(LocalDate applicationDeadline) {
        this.applicationDeadline = applicationDeadline;
    }

    public boolean isReported() {
        return reported;
    }

    public void setReported(boolean reported) {
        this.reported = reported;
    }

    public String getReportReason() {
        return reportReason;
    }

    public void setReportReason(String reportReason) {
        this.reportReason = reportReason;
    }

    public LocalDateTime getReportedAt() {
        return reportedAt;
    }

    public void setReportedAt(LocalDateTime reportedAt) {
        this.reportedAt = reportedAt;
    }

    public JobModerationStatus getModerationStatus() {
        return moderationStatus;
    }

    public void setModerationStatus(JobModerationStatus moderationStatus) {
        this.moderationStatus = moderationStatus;
    }

    public String getModerationNote() {
        return moderationNote;
    }

    public void setModerationNote(String moderationNote) {
        this.moderationNote = moderationNote;
    }

    public String getResponsibilities() {
        return responsibilities;
    }

    public void setResponsibilities(String responsibilities) {
        this.responsibilities = responsibilities;
    }

    public String getJobCategory() {
        return jobCategory;
    }

    public void setJobCategory(String jobCategory) {
        this.jobCategory = jobCategory;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getOfficeLocation() {
        return officeLocation;
    }

    public void setOfficeLocation(String officeLocation) {
        this.officeLocation = officeLocation;
    }

    public SalaryPeriod getSalaryPeriod() {
        return salaryPeriod;
    }

    public void setSalaryPeriod(SalaryPeriod salaryPeriod) {
        this.salaryPeriod = salaryPeriod;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public boolean isSalaryNegotiable() {
        return salaryNegotiable;
    }

    public void setSalaryNegotiable(boolean salaryNegotiable) {
        this.salaryNegotiable = salaryNegotiable;
    }

    public String getEducationalQualification() {
        return educationalQualification;
    }

    public void setEducationalQualification(String educationalQualification) {
        this.educationalQualification = educationalQualification;
    }

    public String getExperienceLevel() {
        return experienceLevel;
    }

    public void setExperienceLevel(String experienceLevel) {
        this.experienceLevel = experienceLevel;
    }

    public Integer getMaxExperience() {
        return maxExperience;
    }

    public void setMaxExperience(Integer maxExperience) {
        this.maxExperience = maxExperience;
    }

    public Integer getVacancies() {
        return vacancies;
    }

    public void setVacancies(Integer vacancies) {
        this.vacancies = vacancies;
    }

    public String getHiringManager() {
        return hiringManager;
    }

    public void setHiringManager(String hiringManager) {
        this.hiringManager = hiringManager;
    }

    public String getAssignedRecruiterIds() {
        return assignedRecruiterIds;
    }

    public void setAssignedRecruiterIds(String assignedRecruiterIds) {
        this.assignedRecruiterIds = assignedRecruiterIds;
    }

    public String getAssignedInterviewerIds() {
        return assignedInterviewerIds;
    }

    public void setAssignedInterviewerIds(String assignedInterviewerIds) {
        this.assignedInterviewerIds = assignedInterviewerIds;
    }

    public String getInterviewRounds() {
        return interviewRounds;
    }

    public void setInterviewRounds(String interviewRounds) {
        this.interviewRounds = interviewRounds;
    }

    public String getScreeningCriteria() {
        return screeningCriteria;
    }

    public void setScreeningCriteria(String screeningCriteria) {
        this.screeningCriteria = screeningCriteria;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(LocalDateTime publishedAt) {
        this.publishedAt = publishedAt;
    }

    public String getBenefits() {
        return benefits;
    }

    public void setBenefits(String benefits) {
        this.benefits = benefits;
    }

    public String getQualifications() {
        return qualifications;
    }

    public void setQualifications(String qualifications) {
        this.qualifications = qualifications;
    }

    public String getScreeningQuestions() {
        return screeningQuestions;
    }

    public void setScreeningQuestions(String screeningQuestions) {
        this.screeningQuestions = screeningQuestions;
    }

    public String getRequiredDocuments() {
        return requiredDocuments;
    }

    public void setRequiredDocuments(String requiredDocuments) {
        this.requiredDocuments = requiredDocuments;
    }

    public LocalDate getOpeningDate() {
        return openingDate;
    }

    public void setOpeningDate(LocalDate openingDate) {
        this.openingDate = openingDate;
    }

    public List<JobSkill> getJobSkills() {
        return jobSkills;
    }

    public void replaceSkills(List<Skill> skills) {
        replaceSkills(skills, List.of());
    }

    public void replaceSkills(List<Skill> requiredSkills, List<Skill> preferredSkills) {
        java.util.Map<Long, Boolean> desired = new java.util.LinkedHashMap<>();
        java.util.Map<Long, Skill> skillById = new java.util.LinkedHashMap<>();

        if (requiredSkills != null) {
            for (Skill skill : requiredSkills) {
                if (skill.getId() != null) {
                    desired.put(skill.getId(), Boolean.TRUE);
                    skillById.putIfAbsent(skill.getId(), skill);
                }
            }
        }
        if (preferredSkills != null) {
            for (Skill skill : preferredSkills) {
                if (skill.getId() != null) {
                    desired.putIfAbsent(skill.getId(), Boolean.FALSE);
                    skillById.putIfAbsent(skill.getId(), skill);
                }
            }
        }

        this.jobSkills.removeIf(
                link -> link.getSkill() == null || !desired.containsKey(link.getSkill().getId())
        );

        java.util.Set<Long> existingIds = new java.util.HashSet<>();
        for (JobSkill link : this.jobSkills) {
            Long skillId = link.getSkill().getId();
            link.setRequired(Boolean.TRUE.equals(desired.get(skillId)));
            existingIds.add(skillId);
        }

        for (java.util.Map.Entry<Long, Boolean> entry : desired.entrySet()) {
            if (!existingIds.contains(entry.getKey())) {
                JobSkill link = new JobSkill();
                link.setJob(this);
                link.setSkill(skillById.get(entry.getKey()));
                link.setRequired(Boolean.TRUE.equals(entry.getValue()));
                this.jobSkills.add(link);
            }
        }
    }

    public LocalDateTime getSubmittedForApprovalAt() {
        return submittedForApprovalAt;
    }

    public void setSubmittedForApprovalAt(LocalDateTime submittedForApprovalAt) {
        this.submittedForApprovalAt = submittedForApprovalAt;
    }

    public User getSubmittedByUser() {
        return submittedByUser;
    }

    public void setSubmittedByUser(User submittedByUser) {
        this.submittedByUser = submittedByUser;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public User getReviewedByUser() {
        return reviewedByUser;
    }

    public void setReviewedByUser(User reviewedByUser) {
        this.reviewedByUser = reviewedByUser;
    }

    public String getReviewDecision() {
        return reviewDecision;
    }

    public void setReviewDecision(String reviewDecision) {
        this.reviewDecision = reviewDecision;
    }

    public String getReviewComments() {
        return reviewComments;
    }

    public void setReviewComments(String reviewComments) {
        this.reviewComments = reviewComments;
    }
}
