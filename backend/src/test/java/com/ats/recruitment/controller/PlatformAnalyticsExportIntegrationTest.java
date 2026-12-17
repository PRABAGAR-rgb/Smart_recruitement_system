package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.CompanyApprovalStatus;
import com.ats.recruitment.entity.EmploymentType;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.entity.WorkMode;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.JobRepository;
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
class PlatformAnalyticsExportIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyAdminRepository companyAdminRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User superAdmin;
    private User companyAdmin;
    private Company companyA;
    private Company companyB;
    private Job jobA;
    private Job jobB;

    @BeforeEach
    void setUp() {
        String suffix = String.valueOf(System.nanoTime());

        superAdmin = createUser("Super Admin", "super.export." + suffix + "@platform.test", Role.SUPER_ADMIN);

        companyA = new Company();
        companyA.setName("Platform Alpha " + suffix);
        companyA.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyA.setActive(true);
        companyA = companyRepository.save(companyA);

        companyB = new Company();
        companyB.setName("Platform Beta " + suffix);
        companyB.setApprovalStatus(CompanyApprovalStatus.APPROVED);
        companyB.setActive(true);
        companyB = companyRepository.save(companyB);

        companyAdmin = createUser("Company Admin", "ca.export." + suffix + "@alpha.test", Role.COMPANY_ADMIN);
        CompanyAdmin ca = new CompanyAdmin();
        ca.setUser(companyAdmin);
        ca.setCompany(companyA);
        companyAdminRepository.save(ca);

        jobA = new Job();
        jobA.setCompany(companyA);
        jobA.setTitle("Alpha Architect " + suffix);
        jobA.setDescription("Alpha role");
        jobA.setLocation("Bengaluru");
        jobA.setEmploymentType(EmploymentType.FULL_TIME);
        jobA.setWorkMode(WorkMode.HYBRID);
        jobA.setStatus(JobStatus.OPEN);
        jobA = jobRepository.save(jobA);

        jobB = new Job();
        jobB.setCompany(companyB);
        jobB.setTitle("Beta Principal " + suffix);
        jobB.setDescription("Beta role");
        jobB.setLocation("Mumbai");
        jobB.setEmploymentType(EmploymentType.FULL_TIME);
        jobB.setWorkMode(WorkMode.REMOTE);
        jobB.setStatus(JobStatus.OPEN);
        jobB = jobRepository.save(jobB);
    }

    @Test
    void onlySuperAdminCanExportPlatformWideCsvExcelAndPdf() throws Exception {
        String superToken = jwtService.generateToken(superAdmin);
        String caToken = jwtService.generateToken(companyAdmin);

        // Non-platform roles cannot access platform-wide export
        mockMvc.perform(get("/api/v1/super-admin/reports/export?format=csv&scope=all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + caToken))
                .andExpect(status().isForbidden());

        // CSV all-companies export includes both companies and jobs
        MvcResult csvAll = mockMvc.perform(get("/api/v1/super-admin/reports/export?format=csv&scope=all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("all-companies")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(".csv")))
                .andReturn();
        String csvText = csvAll.getResponse().getContentAsString();
        assertThat(csvText).contains(companyA.getName(), companyB.getName(), jobA.getTitle(), jobB.getTitle());
        assertThat(csvText).doesNotContain(superAdmin.getPasswordHash());

        // CSV filtered export scopes to selected job
        MvcResult csvFiltered = mockMvc.perform(get("/api/v1/super-admin/reports/export?format=csv&scope=filtered&jobId=" + jobA.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("filtered")))
                .andReturn();
        assertThat(csvFiltered.getResponse().getContentAsString())
                .contains(jobA.getTitle())
                .doesNotContain(jobB.getTitle());

        // XLSX export returns valid OpenXML workbook
        MvcResult xlsxRes = mockMvc.perform(get("/api/v1/super-admin/reports/export?format=xlsx&scope=all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(".xlsx")))
                .andReturn();
        byte[] xlsxBytes = xlsxRes.getResponse().getContentAsByteArray();
        assertThat(xlsxBytes.length).isGreaterThan(200);
        assertThat(xlsxBytes[0]).isEqualTo((byte) 'P');
        assertThat(xlsxBytes[1]).isEqualTo((byte) 'K');

        // PDF export returns valid PDF document with charts & summary
        MvcResult pdfRes = mockMvc.perform(get("/api/v1/super-admin/reports/export?format=pdf&scope=all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + superToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(".pdf")))
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        assertThat(pdfBytes.length).isGreaterThan(500);
        assertThat(new String(pdfBytes, 0, 4)).isEqualTo("%PDF");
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
