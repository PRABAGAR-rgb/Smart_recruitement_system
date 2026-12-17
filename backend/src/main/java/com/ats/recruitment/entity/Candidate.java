package com.ats.recruitment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Candidate profile entity mapped 1:1 with {@link User} via {@code candidates}.
 */
@Entity
@Table(name = "candidates")
public class Candidate extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(length = 30)
    private String phone;

    @Column(length = 150)
    private String location;

    @Column(length = 200)
    private String headline;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(name = "years_of_experience")
    private Integer yearsOfExperience = 0;

    @Column(columnDefinition = "TEXT")
    private String education;

    @Column(columnDefinition = "TEXT")
    private String certifications;

    @Column(name = "linkedin_url", length = 255)
    private String linkedinUrl;

    @Column(name = "portfolio_url", length = 255)
    private String portfolioUrl;

    @Column(name = "profile_picture_path", length = 255)
    private String profilePicturePath;

    @Column(name = "profile_picture_content_type", length = 80)
    private String profilePictureContentType;

    @Column(name = "notify_application_updates")
    private Boolean notifyApplicationUpdates = Boolean.TRUE;

    @Column(name = "notify_interview_invites")
    private Boolean notifyInterviewInvites = Boolean.TRUE;

    @Column(name = "notify_recruiter_messages")
    private Boolean notifyRecruiterMessages = Boolean.TRUE;

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getHeadline() {
        return headline;
    }

    public void setHeadline(String headline) {
        this.headline = headline;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public Integer getYearsOfExperience() {
        return yearsOfExperience;
    }

    public void setYearsOfExperience(Integer yearsOfExperience) {
        this.yearsOfExperience = yearsOfExperience;
    }

    public String getEducation() {
        return education;
    }

    public void setEducation(String education) {
        this.education = education;
    }

    public String getCertifications() {
        return certifications;
    }

    public void setCertifications(String certifications) {
        this.certifications = certifications;
    }

    public String getLinkedinUrl() {
        return linkedinUrl;
    }

    public void setLinkedinUrl(String linkedinUrl) {
        this.linkedinUrl = linkedinUrl;
    }

    public String getPortfolioUrl() {
        return portfolioUrl;
    }

    public void setPortfolioUrl(String portfolioUrl) {
        this.portfolioUrl = portfolioUrl;
    }

    public String getProfilePicturePath() {
        return profilePicturePath;
    }

    public void setProfilePicturePath(String profilePicturePath) {
        this.profilePicturePath = profilePicturePath;
    }

    public String getProfilePictureContentType() {
        return profilePictureContentType;
    }

    public void setProfilePictureContentType(String profilePictureContentType) {
        this.profilePictureContentType = profilePictureContentType;
    }

    public boolean isNotifyApplicationUpdates() {
        return !Boolean.FALSE.equals(notifyApplicationUpdates);
    }

    public void setNotifyApplicationUpdates(Boolean notifyApplicationUpdates) {
        this.notifyApplicationUpdates = notifyApplicationUpdates != null ? notifyApplicationUpdates : Boolean.TRUE;
    }

    public boolean isNotifyInterviewInvites() {
        return !Boolean.FALSE.equals(notifyInterviewInvites);
    }

    public void setNotifyInterviewInvites(Boolean notifyInterviewInvites) {
        this.notifyInterviewInvites = notifyInterviewInvites != null ? notifyInterviewInvites : Boolean.TRUE;
    }

    public boolean isNotifyRecruiterMessages() {
        return !Boolean.FALSE.equals(notifyRecruiterMessages);
    }

    public void setNotifyRecruiterMessages(Boolean notifyRecruiterMessages) {
        this.notifyRecruiterMessages = notifyRecruiterMessages != null ? notifyRecruiterMessages : Boolean.TRUE;
    }
}
