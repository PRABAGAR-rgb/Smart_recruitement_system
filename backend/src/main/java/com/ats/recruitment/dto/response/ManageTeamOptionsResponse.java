package com.ats.recruitment.dto.response;

import java.util.List;

/**
 * Same-company hiring team options (recruiters & interviewers) available when configuring a job opening.
 */
public record ManageTeamOptionsResponse(
        String companyName,
        List<RecruiterOption> recruiters,
        List<InterviewerOption> interviewers
) {
}
