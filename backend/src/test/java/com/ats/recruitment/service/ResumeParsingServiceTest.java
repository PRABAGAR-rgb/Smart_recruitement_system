package com.ats.recruitment.service;

import com.ats.recruitment.entity.ResumeParseStatus;
import com.ats.recruitment.repository.SkillRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResumeParsingServiceTest {

    @Test
    void parsePdfBytesExtractsSkillsExperienceEducationAndCertifications() throws Exception {
        SkillRepository skillRepository = mock(SkillRepository.class);
        when(skillRepository.findAll()).thenReturn(List.of());
        ResumeParsingService service = new ResumeParsingService(skillRepository);

        byte[] pdfBytes = createSamplePdf(List.of(
                "Senior Software Engineer with 5+ years of experience",
                "Skills: Java, Spring Boot, MySQL, React, Docker",
                "Education: Bachelor of Technology in Computer Science",
                "Certifications: AWS Certified Solutions Architect"
        ));

        ResumeParsingService.ParsedResumeResult result = service.parsePdfBytes(pdfBytes);

        assertEquals(ResumeParseStatus.PARSED, result.status());
        assertTrue(result.skills().contains("Java"));
        assertTrue(result.skills().contains("Spring Boot"));
        assertTrue(result.skills().contains("MySQL"));
        assertTrue(result.skills().contains("React"));
        assertEquals(5, result.experienceYears());
        assertNotNull(result.education());
        assertTrue(result.education().contains("Bachelor of Technology"));
        assertNotNull(result.certifications());
        assertTrue(result.certifications().contains("AWS Certified"));
    }

    @Test
    void parsePdfBytesRecoversGracefullyOnCorruptPdf() {
        SkillRepository skillRepository = mock(SkillRepository.class);
        ResumeParsingService service = new ResumeParsingService(skillRepository);

        byte[] corruptPdf = "%PDF-1.4\nnot-a-valid-pdf-stream".getBytes(StandardCharsets.UTF_8);
        ResumeParsingService.ParsedResumeResult result = service.parsePdfBytes(corruptPdf);

        assertEquals(ResumeParseStatus.FAILED, result.status());
        assertNotNull(result.message());
        assertTrue(result.skills().isEmpty());
    }

    private static byte[] createSamplePdf(List<String> lines) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                stream.newLineAtOffset(50, 720);
                for (String line : lines) {
                    stream.showText(line);
                    stream.newLineAtOffset(0, -18);
                }
                stream.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }
}
