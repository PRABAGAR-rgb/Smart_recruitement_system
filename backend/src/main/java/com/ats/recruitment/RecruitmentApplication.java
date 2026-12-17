package com.ats.recruitment;

import com.ats.recruitment.config.BootstrapAdminProperties;
import com.ats.recruitment.config.MailProperties;
import com.ats.recruitment.config.OnboardingProperties;
import com.ats.recruitment.config.PipelineProperties;
import com.ats.recruitment.config.UploadProperties;
import com.ats.recruitment.security.JwtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Entry point for the Smart Recruitment & Applicant Tracking System backend.
 */
@SpringBootApplication
@EnableAsync
@EnableConfigurationProperties({
        JwtProperties.class,
        BootstrapAdminProperties.class,
        UploadProperties.class,
        PipelineProperties.class,
        OnboardingProperties.class,
        MailProperties.class
})
public class RecruitmentApplication {

    public static void main(String[] args) {
        SpringApplication.run(RecruitmentApplication.class, args);
    }
}
