package com.ats.recruitment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Configurable application pipeline stages (ordered list of valid stage identifiers).
 */
@ConfigurationProperties(prefix = "app.pipeline")
public class PipelineProperties {

    private List<String> stages = new ArrayList<>(
            List.of("APPLIED", "SCREENING", "SHORTLISTED", "INTERVIEW", "OFFER", "HIRED", "REJECTED")
    );

    public List<String> getStages() {
        return stages;
    }

    public void setStages(List<String> stages) {
        if (stages != null && !stages.isEmpty()) {
            this.stages = new ArrayList<>(stages);
        }
    }
}
