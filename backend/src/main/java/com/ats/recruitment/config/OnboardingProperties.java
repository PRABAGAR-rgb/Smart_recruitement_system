package com.ats.recruitment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Configurable onboarding checklist templates created automatically when an offer is accepted.
 */
@ConfigurationProperties(prefix = "app.onboarding")
public class OnboardingProperties {

    private List<TaskTemplate> defaultTasks = new ArrayList<>(List.of(
            new TaskTemplate(
                    "Welcome & Start Date Confirmation",
                    "Confirm first-day reporting time, work mode logistics, and point of contact.",
                    "Recruiter",
                    2,
                    true
            ),
            new TaskTemplate(
                    "Workstation & Access Provisioning Request",
                    "Request corporate email, engineering tools, and equipment setup before start date.",
                    "Operations / Admin",
                    5,
                    false
            ),
            new TaskTemplate(
                    "Team Introduction & First-Week Schedule",
                    "Share team welcome schedule and onboarding buddy assignment.",
                    "Hiring Team",
                    7,
                    true
            ),
            new TaskTemplate(
                    "Review Role Expectations & Orientation Guide",
                    "Acknowledge non-sensitive pre-start orientation checklist and handbook links.",
                    "Candidate",
                    7,
                    true
            )
    ));

    public List<TaskTemplate> getDefaultTasks() {
        return defaultTasks;
    }

    public void setDefaultTasks(List<TaskTemplate> defaultTasks) {
        if (defaultTasks != null && !defaultTasks.isEmpty()) {
            this.defaultTasks = new ArrayList<>(defaultTasks);
        }
    }

    public static class TaskTemplate {
        private String title;
        private String description;
        private String ownerLabel = "Recruiter";
        private int dueOffsetDays = 3;
        private boolean candidateVisible = true;

        public TaskTemplate() {
        }

        public TaskTemplate(
                String title,
                String description,
                String ownerLabel,
                int dueOffsetDays,
                boolean candidateVisible
        ) {
            this.title = title;
            this.description = description;
            this.ownerLabel = ownerLabel;
            this.dueOffsetDays = dueOffsetDays;
            this.candidateVisible = candidateVisible;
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

        public String getOwnerLabel() {
            return ownerLabel;
        }

        public void setOwnerLabel(String ownerLabel) {
            this.ownerLabel = ownerLabel;
        }

        public int getDueOffsetDays() {
            return dueOffsetDays;
        }

        public void setDueOffsetDays(int dueOffsetDays) {
            this.dueOffsetDays = dueOffsetDays;
        }

        public boolean isCandidateVisible() {
            return candidateVisible;
        }

        public void setCandidateVisible(boolean candidateVisible) {
            this.candidateVisible = candidateVisible;
        }
    }
}
