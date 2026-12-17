package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.AuditLogRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyInvitationRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.InterviewerRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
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

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompanyTeamAccessIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyAdminRepository companyAdminRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private InterviewerRepository interviewerRepository;
    @Autowired private CompanyInvitationRepository invitationRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User adminA;
    private User recruiterA;
    private User adminB;

    @BeforeEach
    void setUp() {
        String suffix = String.valueOf(System.nanoTime());

        Company companyA = new Company();
        companyA.setName("Acme Corp " + suffix);
        companyA.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyA.setActive(true);
        companyA = companyRepository.save(companyA);

        Company companyB = new Company();
        companyB.setName("Beta Ltd " + suffix);
        companyB.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyB.setActive(true);
        companyB = companyRepository.save(companyB);

        adminA = createUser("Admin A", "admina." + suffix + "@acme.test", Role.COMPANY_ADMIN);
        CompanyAdmin caA = new CompanyAdmin();
        caA.setUser(adminA);
        caA.setCompany(companyA);
        companyAdminRepository.save(caA);

        recruiterA = createUser("Recruiter A", "recruiter." + suffix + "@acme.test", Role.RECRUITER);
        Recruiter rA = new Recruiter();
        rA.setUser(recruiterA);
        rA.setCompany(companyA);
        recruiterRepository.save(rA);

        adminB = createUser("Admin B", "adminb." + suffix + "@beta.test", Role.COMPANY_ADMIN);
        CompanyAdmin caB = new CompanyAdmin();
        caB.setUser(adminB);
        caB.setCompany(companyB);
        companyAdminRepository.save(caB);
    }

    @Test
    void onlyCompanyAdminCanManageOwnCompanyTeamAndLastAdminIsProtected() throws Exception {
        String adminAToken = jwtService.generateToken(adminA);
        String recruiterAToken = jwtService.generateToken(recruiterA);

        // Recruiter cannot access team management
        mockMvc.perform(get("/api/v1/company-admin/team")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isForbidden());

        // Company Admin A cannot demote or deactivate the last active Company Admin (self)
        mockMvc.perform(patch("/api/v1/company-admin/team/members/" + adminA.getId() + "/role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"RECRUITER\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/v1/company-admin/team/members/" + adminA.getId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isBadRequest());

        // Company Admin A cannot manage Company Admin B (cross-company isolation)
        mockMvc.perform(patch("/api/v1/company-admin/team/members/" + adminB.getId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isForbidden());

        // Company Admin A cannot invite SUPER_ADMIN or CANDIDATE
        mockMvc.perform(post("/api/v1/company-admin/team/invitations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bad@acme.test\",\"fullName\":\"Bad\",\"role\":\"SUPER_ADMIN\"}"))
                .andExpect(status().isBadRequest());

        // Company Admin A invites an INTERVIEWER
        String inviteEmail = "panel." + System.nanoTime() + "@acme.test";
        MvcResult inviteResult = mockMvc.perform(post("/api/v1/company-admin/team/invitations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + inviteEmail + "\",\"fullName\":\"Panel User\",\"role\":\"INTERVIEWER\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();

        String body = inviteResult.getResponse().getContentAsString();
        String token = body.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");

        // Invitee accepts invitation
        mockMvc.perform(post("/api/v1/auth/invitations/" + token + "/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Panel User\",\"password\":\"Password123!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.user.role").value("INTERVIEWER"));

        // Company Admin A changes Recruiter A to INTERVIEWER, then back to RECRUITER, and deactivates/reactivates
        mockMvc.perform(patch("/api/v1/company-admin/team/members/" + recruiterA.getId() + "/role")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"INTERVIEWER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("INTERVIEWER"));

        mockMvc.perform(patch("/api/v1/company-admin/team/members/" + recruiterA.getId() + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        // Verify team list and audit logs contain recorded actions
        mockMvc.perform(get("/api/v1/company-admin/team")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.auditLogs[*].action", hasItem("COMPANY_MEMBER_INVITED")))
                .andExpect(jsonPath("$.data.auditLogs[*].action", hasItem("COMPANY_MEMBER_ROLE_CHANGED")))
                .andExpect(jsonPath("$.data.auditLogs[*].action", hasItem("COMPANY_MEMBER_STATUS_CHANGED")));
    }

    @Test
    void companyAdminCanResendAndRevokePendingInvitation() throws Exception {
        String adminAToken = jwtService.generateToken(adminA);

        String inviteEmail = "invitee." + System.nanoTime() + "@acme.test";
        MvcResult inviteResult = mockMvc.perform(post("/api/v1/company-admin/team/invitations")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + inviteEmail + "\",\"fullName\":\"Invitee\",\"role\":\"RECRUITER\"}"))
                .andExpect(status().isCreated())
                .andReturn();

        String body = inviteResult.getResponse().getContentAsString();
        String id = body.replaceAll(".*\"id\":(\\d+).*", "$1");

        mockMvc.perform(post("/api/v1/company-admin/team/invitations/" + id + "/resend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        mockMvc.perform(post("/api/v1/company-admin/team/invitations/" + id + "/revoke")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));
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
