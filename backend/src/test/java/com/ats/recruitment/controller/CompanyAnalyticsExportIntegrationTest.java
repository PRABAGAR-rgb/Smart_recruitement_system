package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.entity.WorkMode;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import com.ats.recruitment.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompanyAnalyticsExportIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyAdminRepository companyAdminRepository;
    @Autowired private RecruiterRepository recruiterRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User adminA;
    private User recruiterA;
    private Job jobA;
    private Job jobB;

    @BeforeEach
    void setUp() {
        String suffix = String.valueOf(System.nanoTime());

        Company companyA = new Company();
        companyA.setName("Export Alpha " + suffix);
        companyA.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyA.setActive(true);
        companyA = companyRepository.save(companyA);

        Company companyB = new Company();
        companyB.setName("Export Beta " + suffix);
        companyB.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyB.setActive(true);
        companyB = companyRepository.save(companyB);

        adminA = createUser("Admin A", "export.admina." + suffix + "@alpha.test", Role.COMPANY_ADMIN);
        CompanyAdmin caA = new CompanyAdmin();
        caA.setUser(adminA);
        caA.setCompany(companyA);
        companyAdminRepository.save(caA);

        recruiterA = createUser("Recruiter A", "export.reca." + suffix + "@alpha.test", Role.RECRUITER);
        Recruiter rA = new Recruiter();
        rA.setUser(recruiterA);
        rA.setCompany(companyA);
        rA = recruiterRepository.save(rA);

        jobA = new Job();
        jobA.setCompany(companyA);
        jobA.setRecruiter(rA);
        jobA.setTitle("Alpha Engineer " + suffix);
        jobA.setDescription("Alpha role");
        jobA.setLocation("Bengaluru");
        jobA.setEmploymentType(EmploymentType.FULL_TIME);
        jobA.setWorkMode(WorkMode.HYBRID);
        jobA.setStatus(JobStatus.OPEN);
        jobA = jobRepository.save(jobA);

        jobB = new Job();
        jobB.setCompany(companyB);
        jobB.setTitle("Beta Secret Role " + suffix);
        jobB.setDescription("Beta role");
        jobB.setLocation("Pune");
        jobB.setEmploymentType(EmploymentType.FULL_TIME);
        jobB.setWorkMode(WorkMode.REMOTE);
        jobB.setStatus(JobStatus.OPEN);
        jobB = jobRepository.save(jobB);
    }

    @Test
    void onlyCompanyAdminCanExportOwnCompanyAnalyticsAsCsvAndXlsx() throws Exception {
        String adminAToken = jwtService.generateToken(adminA);
        String recruiterAToken = jwtService.generateToken(recruiterA);

        // Recruiter cannot access export endpoint
        mockMvc.perform(get("/api/v1/company-admin/reports/export?format=csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterAToken))
                .andExpect(status().isForbidden());

        // Cross-company job filter is rejected
        mockMvc.perform(get("/api/v1/company-admin/reports/export?format=csv&jobId=" + jobB.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken))
                .andExpect(status().isForbidden());

        // CSV export contains company A job and excludes company B job
        MvcResult csvRes = mockMvc.perform(get("/api/v1/company-admin/reports/export?format=csv")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(".csv")))
                .andReturn();
        String csvBody = csvRes.getResponse().getContentAsString();
        assertThat(csvBody).contains(jobA.getTitle());
        assertThat(csvBody).doesNotContain(jobB.getTitle());

        // XLSX export returns valid ZIP/OpenXML payload
        MvcResult xlsxRes = mockMvc.perform(get("/api/v1/company-admin/reports/export?format=xlsx")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminAToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(".xlsx")))
                .andReturn();
        byte[] bytes = xlsxRes.getResponse().getContentAsByteArray();
        assertThat(bytes.length).isGreaterThan(200);
        assertThat(bytes[0]).isEqualTo((byte) 'P');
        assertThat(bytes[1]).isEqualTo((byte) 'K');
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
