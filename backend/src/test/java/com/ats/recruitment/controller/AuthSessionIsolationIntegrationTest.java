package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Candidate;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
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
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthSessionIsolationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyAdminRepository companyAdminRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private CandidateRepository candidateRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private final ObjectMapper mapper = new ObjectMapper();

    private String superAdminEmail;
    private String companyAdminEmail;
    private String recruiterEmail;
    private String candidateEmail;

    @BeforeEach
    void setUp() {
        String suffix = String.valueOf(System.nanoTime());

        Company company = new Company();
        company.setName("Session Corp " + suffix);
        company.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        company.setActive(true);
        company = companyRepository.save(company);

        superAdminEmail = "super.session." + suffix + "@platform.test";
        createUser("Super Admin", superAdminEmail, Role.SUPER_ADMIN);

        companyAdminEmail = "ca.session." + suffix + "@corp.test";
        User caUser = createUser("Company Admin", companyAdminEmail, Role.COMPANY_ADMIN);
        CompanyAdmin ca = new CompanyAdmin();
        ca.setUser(caUser);
        ca.setCompany(company);
        companyAdminRepository.save(ca);

        recruiterEmail = "rec.session." + suffix + "@corp.test";
        User recUser = createUser("Recruiter User", recruiterEmail, Role.RECRUITER);
        Recruiter r = new Recruiter();
        r.setUser(recUser);
        r.setCompany(company);
        recruiterRepository.save(r);

        candidateEmail = "cand.session." + suffix + "@mail.test";
        User candUser = createUser("Candidate User", candidateEmail, Role.CANDIDATE);
        Candidate c = new Candidate();
        c.setUser(candUser);
        c.setYearsOfExperience(2);
        candidateRepository.save(c);
    }

    @Test
    void loginSessionRestoreAndRoleBoundariesWorkForAllRolesAndAccountSwitching() throws Exception {
        // 1. Company Admin login + /auth/me (refresh) + workspace isolation
        String caToken = loginAndGetToken(companyAdminEmail, "COMPANY_ADMIN");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + caToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(companyAdminEmail))
                .andExpect(jsonPath("$.data.role").value("COMPANY_ADMIN"));
        mockMvc.perform(get("/api/v1/company-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + caToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/super-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + caToken))
                .andExpect(status().isForbidden());

        // 2. Super Admin login + /auth/me + workspace isolation
        String superToken = loginAndGetToken(superAdminEmail, "SUPER_ADMIN");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(superAdminEmail))
                .andExpect(jsonPath("$.data.role").value("SUPER_ADMIN"));
        mockMvc.perform(get("/api/v1/super-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/company-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superToken))
                .andExpect(status().isForbidden());

        // 3. Recruiter login + /auth/me + workspace isolation
        String recToken = loginAndGetToken(recruiterEmail, "RECRUITER");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(recruiterEmail))
                .andExpect(jsonPath("$.data.role").value("RECRUITER"));
        mockMvc.perform(get("/api/v1/manage/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/company-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recToken))
                .andExpect(status().isForbidden());

        // 4. Candidate login + /auth/me + workspace isolation
        String candToken = loginAndGetToken(candidateEmail, "CANDIDATE");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(candidateEmail))
                .andExpect(jsonPath("$.data.role").value("CANDIDATE"));
        mockMvc.perform(get("/api/v1/candidate/dashboard")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/company-admin/overview")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candToken))
                .andExpect(status().isForbidden());

        // 5. Switching back from Super Admin to Company Admin yields Company Admin on /auth/me
        String switchedCaToken = loginAndGetToken(companyAdminEmail, "COMPANY_ADMIN");
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + switchedCaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(companyAdminEmail))
                .andExpect(jsonPath("$.data.role").value("COMPANY_ADMIN"));
    }

    private String loginAndGetToken(String email, String expectedRole) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email + "\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(email))
                .andExpect(jsonPath("$.data.user.role").value(expectedRole))
                .andReturn();
        return mapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    private User createUser(String name, String email, Role role) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Password123!"));
        u.setRole(role);
        u.setActive(true);
        return userRepository.save(u);
    }
}
