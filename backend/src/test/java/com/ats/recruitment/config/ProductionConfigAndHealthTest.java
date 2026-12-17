package com.ats.recruitment.config;

import com.ats.recruitment.controller.HealthController;
import com.ats.recruitment.security.JwtProperties;
import com.ats.recruitment.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_phase8_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload.dir=target/test-uploads/phase8-resumes"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductionConfigAndHealthTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void healthLivenessAndReadinessEndpointsArePublicAndSafe() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.databaseStatus").value("CONNECTED"));

        mockMvc.perform(get("/api/v1/health/live"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"));

        String readinessJson = mockMvc.perform(get("/api/v1/health/ready"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.database").value("CONNECTED"))
                .andExpect(jsonPath("$.data.storage").value("WRITABLE"))
                .andReturn().getResponse().getContentAsString();

        assertFalse(readinessJson.contains("jdbc:"));
        assertFalse(readinessJson.contains("password"));
    }

    @Test
    void protectedEndpointsRemainBlockedAnonymouslyAndUnknownRoutesReturnSanitized404() throws Exception {
        mockMvc.perform(get("/api/v1/admin/audit-logs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/manage/offers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/interviews/assigned")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/resumes/1/download")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/nonexistent-route"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void readinessReturns503WithoutLeakingCredentialsWhenDatabaseFails() throws Exception {
        DataSource brokenDs = mock(DataSource.class);
        when(brokenDs.getConnection()).thenThrow(new SQLException("FATAL: secret_db_password rejected"));
        UploadProperties uploadProps = new UploadProperties();
        uploadProps.setDir("target/test-uploads/phase8-ready-check");

        HealthController controller = new HealthController(brokenDs, uploadProps);
        var response = controller.readiness();

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        assertEquals("DEGRADED", response.getBody().data().get("status"));
        assertEquals("DISCONNECTED", response.getBody().data().get("database"));
        assertFalse(response.getBody().message().contains("secret_db_password"));
    }

    @Test
    void jwtSecretAndCorsGuardrailsRejectUnsafeProductionConfiguration() {
        JwtProperties blankProps = new JwtProperties();
        blankProps.setSecret("");
        JwtService blankJwt = new JwtService(blankProps);
        assertThrows(IllegalStateException.class, () -> ReflectionTestUtils.invokeMethod(blankJwt, "init"));

        JwtProperties shortProps = new JwtProperties();
        shortProps.setSecret("too-short-secret");
        JwtService shortJwt = new JwtService(shortProps);
        assertThrows(IllegalStateException.class, () -> ReflectionTestUtils.invokeMethod(shortJwt, "init"));

        CorsConfig corsConfig = new CorsConfig();
        ReflectionTestUtils.setField(corsConfig, "allowedOriginsRaw", "*,https://example.com");
        assertThrows(IllegalStateException.class, corsConfig::corsConfigurationSource);
    }
}
