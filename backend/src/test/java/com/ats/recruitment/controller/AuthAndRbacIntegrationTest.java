package com.ats.recruitment.controller;

import com.ats.recruitment.entity.Role;
import com.ats.recruitment.entity.User;
import com.ats.recruitment.repository.CandidateRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:smart_ats_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndRbacIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CandidateRepository candidateRepository;

    @Autowired
    private RecruiterRepository recruiterRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    public void cleanDatabase() {
        recruiterRepository.deleteAll();
        candidateRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();
    }

    @Test
    void candidateRegistrationHashesPasswordCreatesProfileAndReturnsJwt() throws Exception {
        String body = """
                {
                  "fullName": "Asha Patel",
                  "email": "Asha.Patel@Example.com",
                  "password": "StrongPassword123!"
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.email").value("asha.patel@example.com"))
                .andExpect(jsonPath("$.data.user.role").value("CANDIDATE"))
                .andExpect(jsonPath("$.data.user.passwordHash").doesNotExist())
                .andReturn();

        User saved = userRepository.findByEmailIgnoreCase("asha.patel@example.com").orElseThrow();
        assertNotEquals("StrongPassword123!", saved.getPasswordHash());
        assertTrue(passwordEncoder.matches("StrongPassword123!", saved.getPasswordHash()));
        assertEquals(Role.CANDIDATE, saved.getRole());
        assertTrue(candidateRepository.findByUserId(saved.getId()).isPresent());

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = json.path("data").path("accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("asha.patel@example.com"))
                .andExpect(jsonPath("$.data.role").value("CANDIDATE"));
    }

    @Test
    void publicRegistrationRejectsPrivilegedRolesAndDuplicateEmails() throws Exception {
        String adminRegister = """
                {
                  "fullName": "Self Promoter",
                  "email": "promoter@example.com",
                  "password": "StrongPassword123!",
                  "role": "ADMIN"
                }
                """;
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminRegister))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        String recruiterRegister = """
                {
                  "fullName": "Self Recruiter",
                  "email": "recruiter-attempt@example.com",
                  "password": "StrongPassword123!",
                  "role": "RECRUITER"
                }
                """;
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recruiterRegister))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        String validCandidate = """
                {
                  "fullName": "First User",
                  "email": "dup@example.com",
                  "password": "StrongPassword123!"
                }
                """;
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCandidate))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCandidate))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(post("/api/v1/auth/register")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "A",
                                  "email": "not-an-email",
                                  "password": "short"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.data.fullName").isNotEmpty())
                .andExpect(jsonPath("$.data.email").isNotEmpty())
                .andExpect(jsonPath("$.data.password").isNotEmpty());
    }

    @Test
    void loginRejectsBadCredentialsAndDeactivatedAccounts() throws Exception {
        User user = new User();
        user.setFullName("Deactivated Candidate");
        user.setEmail("inactive@example.com");
        user.setPasswordHash(passwordEncoder.encode("SecretPass123!"));
        user.setRole(Role.CANDIDATE);
        user.setActive(false);
        userRepository.save(user);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"inactive@example.com","password":"WrongPassword"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password."));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"inactive@example.com","password":"SecretPass123!"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Account is deactivated. Please contact an administrator."));
    }

    @Test
    void protectedRoutesRejectMissingInvalidAndExpiredTokens() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-valid-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid authentication token."));

        String expiredToken = Jwts.builder()
                .subject("someone@example.com")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Access token has expired. Please sign in again."));
    }

    @Test
    void roleBasedAccessControlEnforcesPermissionsAcrossCandidateRecruiterAndAdmin() throws Exception {
        // Seed Admin account directly
        User admin = new User();
        admin.setFullName("Platform Admin");
        admin.setEmail("admin@example.com");
        admin.setPasswordHash(passwordEncoder.encode("AdminSecret123!"));
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        userRepository.save(admin);

        // Register Candidate
        String candidateToken = registerAndExtractToken("Candidate One", "cand1@example.com", "Candidate123!");
        String adminToken = loginAndExtractToken("admin@example.com", "AdminSecret123!");

        // Candidate can read/update candidate profile, but is forbidden from recruiter & admin APIs
        mockMvc.perform(get("/api/v1/candidate/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("cand1@example.com"));

        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};
        MockMultipartFile validPng = new MockMultipartFile("file", "avatar.png", "image/png", pngHeader);
        MockMultipartFile invalidFile = new MockMultipartFile(
                "file", "bad.svg", "image/svg+xml", "<svg></svg>".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/v1/candidate/profile/picture")
                        .file(invalidFile)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(multipart("/api/v1/candidate/profile/picture")
                        .file(validPng)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profilePicture").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")));

        mockMvc.perform(get("/api/v1/candidate/profile/picture")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.IMAGE_PNG_VALUE));

        mockMvc.perform(delete("/api/v1/candidate/profile/picture")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profilePicture").isEmpty());

        mockMvc.perform(put("/api/v1/candidate/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Candidate One",
                                  "headline": "Java & React Engineer",
                                  "yearsOfExperience": 3
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.headline").value("Java & React Engineer"));

        mockMvc.perform(get("/api/v1/recruiter/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + candidateToken))
                .andExpect(status().isForbidden());

        // Admin creates a Recruiter user with company, and cannot access candidate/recruiter endpoints
        mockMvc.perform(get("/api/v1/candidate/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        MvcResult createRecruiterResult = mockMvc.perform(post("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Riya HR",
                                  "email": "riya@acme.com",
                                  "password": "Recruiter123!",
                                  "role": "RECRUITER",
                                  "companyName": "Acme Corp",
                                  "companyIndustry": "Software",
                                  "jobTitle": "Talent Partner"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("RECRUITER"))
                .andReturn();

        Long recruiterUserId = objectMapper.readTree(createRecruiterResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Recruiter logs in and accesses recruiter profile, blocked from admin & candidate APIs
        String recruiterToken = loginAndExtractToken("riya@acme.com", "Recruiter123!");

        mockMvc.perform(get("/api/v1/recruiter/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.company.name").value("Acme Corp"))
                .andExpect(jsonPath("$.data.jobTitle").value("Talent Partner"));

        mockMvc.perform(multipart("/api/v1/recruiter/profile/picture")
                        .file(validPng)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profilePicture").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")));

        mockMvc.perform(get("/api/v1/recruiter/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profilePicture").value(org.hamcrest.Matchers.startsWith("data:image/png;base64,")));

        mockMvc.perform(get("/api/v1/recruiter/profile/picture")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.IMAGE_PNG_VALUE));

        mockMvc.perform(delete("/api/v1/recruiter/profile/picture")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profilePicture").isEmpty());

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/candidate/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());

        // Admin deactivates recruiter; existing JWT must be rejected immediately
        mockMvc.perform(patch("/api/v1/admin/users/" + recruiterUserId + "/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"active": false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        mockMvc.perform(get("/api/v1/recruiter/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + recruiterToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Account is deactivated. Please contact an administrator."));
    }

    @Test
    void corsAllowsFrontendOriginPreflightAndRejectsDisallowedOrigins() throws Exception {
        mockMvc.perform(options("/api/v1/auth/register")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization, Content-Type, Accept"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                        org.hamcrest.Matchers.containsString("POST")));

        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Blocked Origin",
                                  "email": "blocked@example.com",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    private String registerAndExtractToken(String fullName, String email, String password) throws Exception {
        String body = """
                {
                  "fullName": "%s",
                  "email": "%s",
                  "password": "%s"
                }
                """.formatted(fullName, email, password);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    private String loginAndExtractToken(String email, String password) throws Exception {
        String body = """
                {
                  "email": "%s",
                  "password": "%s"
                }
                """.formatted(email, password);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }
}
