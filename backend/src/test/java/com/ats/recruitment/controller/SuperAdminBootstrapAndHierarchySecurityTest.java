package com.ats.recruitment.controller;

import com.ats.recruitment.config.AdminBootstrapRunner;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_bootstrap_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.bootstrap-admin.enabled=true",
        "app.bootstrap-admin.username=Bootstrapped Admin",
        "app.bootstrap-admin.password=SecureBoot#123",
        "app.bootstrap-admin.role=SUPER_ADMIN",
        "app.upload.dir=target/test-uploads/bootstrap-resumes"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SuperAdminBootstrapAndHierarchySecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AdminBootstrapRunner adminBootstrapRunner;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyAdminRepository companyAdminRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @Test
    void bootstrapCreatesSingleBcryptSuperAdminAndSupportsUsernameAndEmailLogin() throws Exception {
        // Re-running bootstrap must not duplicate the Super Admin account
        adminBootstrapRunner.run();
        adminBootstrapRunner.run();

        User seeded = userRepository.findByUsernameIgnoreCase("Bootstrapped Admin").orElseThrow();
        assertEquals(Role.SUPER_ADMIN, seeded.getRole());
        assertTrue(seeded.isActive());
        assertEquals(1L, userRepository.countByRoleAndActiveTrue(Role.SUPER_ADMIN));

        // Stored hash uses BCrypt, never plaintext
        assertNotEquals("SecureBoot#123", seeded.getPasswordHash());
        assertTrue(seeded.getPasswordHash().startsWith("$2"));
        assertTrue(passwordEncoder.matches("SecureBoot#123", seeded.getPasswordHash()));

        // Login with username (including spaces)
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "identifier": "Bootstrapped Admin",
                                  "password": "SecureBoot#123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.data.user.username").value("Bootstrapped Admin"))
                .andReturn();

        String loginJson = loginRes.getResponse().getContentAsString();
        assertFalse(loginJson.contains("SecureBoot#123"));
        assertFalse(loginJson.contains("passwordHash"));

        JsonNode loginNode = objectMapper.readTree(loginJson).path("data");
        String superAdminToken = loginNode.path("accessToken").asString();

        // Seeded Super Admin can inspect /auth/me and access Role Hierarchy endpoint
        String meJson = mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("SUPER_ADMIN"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(meJson.contains("SecureBoot#123"));

        mockMvc.perform(get("/api/v1/super-admin/role-hierarchy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.data[1].role").value("COMPANY_ADMIN"))
                .andExpect(jsonPath("$.data[2].role").value("RECRUITER"))
                .andExpect(jsonPath("$.data[3].role").value("CANDIDATE"));

        // Existing email-based candidate login still works cleanly
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Existing Candidate",
                                  "email": "existing.cand@test.local",
                                  "password": "CandidatePass#123"
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "existing.cand@test.local",
                                  "password": "CandidatePass#123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("CANDIDATE"));

        // Super Admin cannot modify their own role
        mockMvc.perform(patch("/api/v1/admin/users/" + seeded.getId() + "/role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CANDIDATE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void roleHierarchyEndpointBlocksAllNonSuperAdminRolesAndUnauthorizedEscalation() throws Exception {
        Company company = new Company();
        company.setName("Hierarchy Guard Corp");
        company.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        company.setActive(true);
        company = companyRepository.save(company);

        User companyAdminUser = createUser("CA User", "ca-guard@test.local", Role.COMPANY_ADMIN);
        CompanyAdmin ca = new CompanyAdmin();
        ca.setUser(companyAdminUser);
        ca.setCompany(company);
        companyAdminRepository.save(ca);

        User recruiterUser = createUser("Rec User", "rec-guard@test.local", Role.RECRUITER);
        Recruiter rec = new Recruiter();
        rec.setUser(recruiterUser);
        rec.setCompany(company);
        recruiterRepository.save(rec);

        User candidateUser = createUser("Cand User", "cand-guard@test.local", Role.CANDIDATE);
        User legacyAdminUser = createUser("Legacy Admin", "legacy-admin@test.local", Role.ADMIN);

        String caToken = jwtService.generateToken(companyAdminUser);
        String recToken = jwtService.generateToken(recruiterUser);
        String candToken = jwtService.generateToken(candidateUser);
        String legacyAdminToken = jwtService.generateToken(legacyAdminUser);

        // Anonymous rejected with 401
        mockMvc.perform(get("/api/v1/super-admin/role-hierarchy"))
                .andExpect(status().isUnauthorized());

        // COMPANY_ADMIN, RECRUITER, CANDIDATE, and legacy ADMIN rejected with 403
        mockMvc.perform(get("/api/v1/super-admin/role-hierarchy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + caToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/super-admin/role-hierarchy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/super-admin/role-hierarchy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/super-admin/role-hierarchy")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + legacyAdminToken))
                .andExpect(status().isForbidden());

        // Non-Super Admin cannot create a SUPER_ADMIN account via admin endpoint
        mockMvc.perform(post("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + legacyAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Unauthorized Escalation",
                                  "email": "escalated@test.local",
                                  "password": "Password123!",
                                  "role": "SUPER_ADMIN"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    private User createUser(String fullName, String email, Role role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("Password123!"));
        user.setRole(role);
        user.setActive(true);
        return userRepository.save(user);
    }
}
