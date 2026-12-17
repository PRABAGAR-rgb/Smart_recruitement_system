package com.ats.recruitment.service;

import com.ats.recruitment.dto.response.OperationalReportResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.Interview;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.CompanyRepository;
import com.ats.recruitment.repository.InterviewRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.OfferRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import com.ats.recruitment.service.AnalyticsExportFormatter.Sheet;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Generates platform-wide CSV, Excel (.xlsx), and PDF analytics exports for {@code SUPER_ADMIN} / {@code ADMIN}.
 */
@Service
public class PlatformAnalyticsExportService {

    private static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final CompanyRepository companyRepository;
    private final JobRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final OfferRepository offerRepository;
    private final OperationalReportService operationalReportService;

    public PlatformAnalyticsExportService(
            CompanyRepository companyRepository,
            JobRepository jobRepository,
            ApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            OfferRepository offerRepository,
            OperationalReportService operationalReportService
    ) {
        this.companyRepository = companyRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.offerRepository = offerRepository;
        this.operationalReportService = operationalReportService;
    }

    public record ExportPayload(byte[] bytes, String contentType, String filename) {
    }

    @Transactional(readOnly = true)
    public ExportPayload exportPlatformAnalytics(
            AuthenticatedUser currentUser,
            String format,
            String scope,
            Long jobIdFilter,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        if (currentUser == null || !currentUser.getRole().isPlatformAdmin()) {
            throw new ForbiddenException("Only Super Admins can export platform-wide analytics.");
        }

        String normalizedFormat = format == null ? "csv" : format.trim().toLowerCase(Locale.ROOT);
        if (!normalizedFormat.equals("csv") && !normalizedFormat.equals("xlsx") && !normalizedFormat.equals("pdf")) {
            throw new BadRequestException("Unsupported export format. Use 'csv', 'xlsx', or 'pdf'.");
        }

        boolean exportAll = "all".equalsIgnoreCase(scope != null ? scope.trim() : "");
        Long effectiveJobId = exportAll ? null : jobIdFilter;
        LocalDate effectiveFrom = exportAll ? null : fromDate;
        LocalDate effectiveTo = exportAll ? null : toDate;

        OperationalReportResponse report = operationalReportService.getOperationalReport(
                currentUser, effectiveJobId, effectiveFrom, effectiveTo
        );

        List<Company> companies = companyRepository.findAllByOrderByNameAsc();
        List<Job> jobs = jobRepository.findAllByOrderByCreatedAtDesc();
        if (effectiveJobId != null) {
            jobs = jobs.stream().filter(j -> j.getId().equals(effectiveJobId)).toList();
            var companyIds = jobs.stream().map(j -> j.getCompany().getId()).collect(Collectors.toSet());
            companies = companies.stream().filter(c -> companyIds.contains(c.getId())).toList();
        }
        List<Long> jobIds = jobs.stream().map(Job::getId).toList();

        List<Application> apps = jobIds.isEmpty()
                ? List.of()
                : applicationRepository.findAllByJobIdInOrderByAppliedAtDesc(jobIds).stream()
                .filter(a -> isWithinRange(a.getAppliedAt(), effectiveFrom, effectiveTo))
                .toList();
        List<Interview> interviews = jobIds.isEmpty()
                ? List.of()
                : interviewRepository.findAllByApplicationJobIdIn(jobIds).stream()
                .filter(i -> isWithinRange(i.getScheduledAt(), effectiveFrom, effectiveTo))
                .toList();
        List<Offer> offers = jobIds.isEmpty()
                ? List.of()
                : offerRepository.findAllByApplicationJobIdIn(jobIds).stream()
                .filter(o -> isWithinRange(o.getCreatedAt(), effectiveFrom, effectiveTo))
                .toList();

        long rejectionsCount = apps.stream().filter(a -> "REJECTED".equalsIgnoreCase(a.getStatus())).count();
        String scopeLabel = exportAll ? "All Platform Data" : "Filtered Results";
        String filterJobLabel = effectiveJobId != null
                ? jobs.stream().findFirst().map(j -> j.getTitle() + " (#" + j.getId() + ")").orElse("#" + effectiveJobId)
                : "All Jobs";

        List<Sheet> sheets = buildSheets(
                scopeLabel, filterJobLabel, effectiveFrom, effectiveTo,
                report, companies, jobs, apps, interviews, offers, rejectionsCount
        );

        String dateStamp = LocalDate.now(IST_ZONE).format(DATE_FMT);
        String scopeSlug = exportAll ? "all-companies" : "filtered";

        return switch (normalizedFormat) {
            case "xlsx" -> new ExportPayload(
                    AnalyticsExportFormatter.renderXlsx(sheets),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "talentpulse-platform-analytics-" + scopeSlug + "-" + dateStamp + ".xlsx"
            );
            case "pdf" -> new ExportPayload(
                    renderPdf(scopeLabel, filterJobLabel, effectiveFrom, effectiveTo,
                            report, companies, apps, interviews, offers, rejectionsCount),
                    "application/pdf",
                    "talentpulse-platform-analytics-" + scopeSlug + "-" + dateStamp + ".pdf"
            );
            default -> new ExportPayload(
                    AnalyticsExportFormatter.renderCsv(sheets),
                    "text/csv; charset=UTF-8",
                    "talentpulse-platform-analytics-" + scopeSlug + "-" + dateStamp + ".csv"
            );
        };
    }

    private List<Sheet> buildSheets(
            String scopeLabel,
            String filterJobLabel,
            LocalDate fromDate,
            LocalDate toDate,
            OperationalReportResponse report,
            List<Company> companies,
            List<Job> jobs,
            List<Application> apps,
            List<Interview> interviews,
            List<Offer> offers,
            long rejectionsCount
    ) {
        List<Sheet> list = new ArrayList<>();

        // 1. Summary
        List<List<String>> summary = new ArrayList<>();
        summary.add(List.of("Metric", "Value"));
        summary.add(List.of("Export Scope", scopeLabel));
        summary.add(List.of("Export Date (IST)", LocalDate.now(IST_ZONE).format(DATE_FMT)));
        summary.add(List.of("Job Filter", filterJobLabel));
        summary.add(List.of("From Date", fromDate != null ? fromDate.format(DATE_FMT) : "All"));
        summary.add(List.of("To Date", toDate != null ? toDate.format(DATE_FMT) : "All"));
        summary.add(List.of("Total Companies", String.valueOf(companies.size())));
        summary.add(List.of("Active Companies", String.valueOf(companies.stream().filter(Company::isActive).count())));
        summary.add(List.of("Total Jobs In Scope", String.valueOf(report.totalJobsInScope())));
        summary.add(List.of("Open Jobs In Scope", String.valueOf(report.openJobsInScope())));
        summary.add(List.of("Total Applications", String.valueOf(report.totalApplications())));
        summary.add(List.of("Total Interviews", String.valueOf(interviews.size())));
        summary.add(List.of("Total Offers", String.valueOf(report.offers().totalOffers())));
        summary.add(List.of("Offers Responded", String.valueOf(report.offers().respondedCount())));
        summary.add(List.of("Offers Accepted", String.valueOf(report.offers().acceptedCount())));
        summary.add(List.of("Offer Acceptance Rate (Responded %)",
                report.offers().acceptanceRateRespondedPercent() != null
                        ? String.valueOf(report.offers().acceptanceRateRespondedPercent()) : "N/A"));
        summary.add(List.of("Offer Acceptance Rate (Issued %)",
                report.offers().acceptanceRateIssuedPercent() != null
                        ? String.valueOf(report.offers().acceptanceRateIssuedPercent()) : "N/A"));
        summary.add(List.of("Total Hired", String.valueOf(report.timeToHire().totalHiredApplications())));
        summary.add(List.of("Total Rejected", String.valueOf(rejectionsCount)));
        summary.add(List.of("Average Time to Hire (Days)",
                report.timeToHire().averageDays() != null ? String.valueOf(report.timeToHire().averageDays()) : "N/A"));
        summary.add(List.of("Median Time to Hire (Days)",
                report.timeToHire().medianDays() != null ? String.valueOf(report.timeToHire().medianDays()) : "N/A"));
        list.add(new Sheet("Platform Summary", summary));

        // 2. Company Activity
        List<List<String>> companyRows = new ArrayList<>();
        companyRows.add(List.of("Company ID", "Company Name", "Approval Status", "Active", "Total Jobs", "Open Jobs", "Applications", "Interviews", "Offers", "Accepted Offers", "Hired", "Rejected"));
        if (companies.isEmpty()) {
            companyRows.add(List.of("-", "No companies in selected scope", "-", "-", "0", "0", "0", "0", "0", "0", "0", "0"));
        } else {
            for (Company c : companies) {
                List<Job> cJobs = jobs.stream().filter(j -> j.getCompany().getId().equals(c.getId())).toList();
                var cJobIds = cJobs.stream().map(Job::getId).collect(Collectors.toSet());
                List<Application> cApps = apps.stream().filter(a -> cJobIds.contains(a.getJob().getId())).toList();
                var cAppIds = cApps.stream().map(Application::getId).collect(Collectors.toSet());
                long cInterviews = interviews.stream().filter(i -> cAppIds.contains(i.getApplication().getId())).count();
                List<Offer> cOffers = offers.stream().filter(o -> cAppIds.contains(o.getApplication().getId())).toList();
                long cAccepted = cOffers.stream().filter(o -> o.getStatus() != null && "ACCEPTED".equals(o.getStatus().name())).count();
                long cHired = cApps.stream().filter(a -> "HIRED".equalsIgnoreCase(a.getStatus())).count();
                long cRejected = cApps.stream().filter(a -> "REJECTED".equalsIgnoreCase(a.getStatus())).count();

                companyRows.add(List.of(
                        String.valueOf(c.getId()),
                        safe(c.getName()),
                        c.getApprovalStatus() != null ? c.getApprovalStatus().name() : "",
                        c.isActive() ? "ACTIVE" : "SUSPENDED",
                        String.valueOf(cJobs.size()),
                        String.valueOf(cJobs.stream().filter(j -> j.getStatus() == JobStatus.OPEN).count()),
                        String.valueOf(cApps.size()),
                        String.valueOf(cInterviews),
                        String.valueOf(cOffers.size()),
                        String.valueOf(cAccepted),
                        String.valueOf(cHired),
                        String.valueOf(cRejected)
                ));
            }
        }
        list.add(new Sheet("Company Activity", companyRows));

        // 3. Job Activity
        Map<Long, Job> jobMap = jobs.stream().collect(Collectors.toMap(Job::getId, j -> j, (a, b) -> a));
        List<List<String>> jobRows = new ArrayList<>();
        jobRows.add(List.of("Job ID", "Company", "Title", "Status", "Created Date", "Closing Date", "Days Open", "Applications", "Active Pipeline", "Interviews", "Offers Issued", "Offers Accepted", "Hired"));
        if (report.jobActivity().isEmpty()) {
            jobRows.add(List.of("-", "-", "No job openings in selected scope", "-", "-", "-", "0", "0", "0", "0", "0", "0", "0"));
        } else {
            for (var j : report.jobActivity()) {
                Job entity = jobMap.get(j.jobId());
                String deadline = entity != null && entity.getApplicationDeadline() != null
                        ? entity.getApplicationDeadline().format(DATE_FMT) : "";
                jobRows.add(List.of(
                        String.valueOf(j.jobId()),
                        safe(j.companyName()),
                        safe(j.title()),
                        j.status() != null ? j.status().name() : "",
                        j.createdAt() != null ? j.createdAt().toLocalDate().format(DATE_FMT) : "",
                        deadline,
                        j.daysOpen() != null ? String.valueOf(j.daysOpen()) : "0",
                        String.valueOf(j.applicationsCount()),
                        String.valueOf(j.activePipelineCount()),
                        String.valueOf(j.interviewsCount()),
                        String.valueOf(j.offersIssuedCount()),
                        String.valueOf(j.offersAcceptedCount()),
                        String.valueOf(j.hiredCount())
                ));
            }
        }
        list.add(new Sheet("Job Activity", jobRows));

        // 4. Pipeline & Stage Dwell
        List<List<String>> pipeline = new ArrayList<>();
        pipeline.add(List.of("Stage", "Applications", "Share (%)", "Completed Transitions", "Avg Days", "Min Days", "Max Days"));
        Map<String, OperationalReportResponse.StageDurationItem> dwellMap = new LinkedHashMap<>();
        for (var d : report.timeInStage()) {
            dwellMap.put(d.stage(), d);
        }
        if (report.pipelineVolume().isEmpty()) {
            pipeline.add(List.of("No applications in selected scope", "0", "0", "0", "N/A", "N/A", "N/A"));
        } else {
            for (var p : report.pipelineVolume()) {
                var d = dwellMap.get(p.stage());
                pipeline.add(List.of(
                        p.stage(),
                        String.valueOf(p.count()),
                        String.valueOf(p.percentageOfTotal()),
                        d != null ? String.valueOf(d.completedTransitions()) : "0",
                        d != null && d.averageDays() != null ? String.valueOf(d.averageDays()) : "N/A",
                        d != null && d.minDays() != null ? String.valueOf(d.minDays()) : "N/A",
                        d != null && d.maxDays() != null ? String.valueOf(d.maxDays()) : "N/A"
                ));
            }
        }
        list.add(new Sheet("Pipeline & Dwell", pipeline));

        // 5. Interview & Offer Outcomes
        List<List<String>> outcomes = new ArrayList<>();
        outcomes.add(List.of("Category", "Status / Metric", "Count / Rate"));
        for (InterviewStatus st : InterviewStatus.values()) {
            long count = interviews.stream().filter(i -> i.getStatus() == st).count();
            outcomes.add(List.of("Interview", st.name(), String.valueOf(count)));
        }
        outcomes.add(List.of("Offer", "DRAFT", String.valueOf(report.offers().draftCount())));
        outcomes.add(List.of("Offer", "SENT_PENDING", String.valueOf(report.offers().sentPendingCount())));
        outcomes.add(List.of("Offer", "ACCEPTED", String.valueOf(report.offers().acceptedCount())));
        outcomes.add(List.of("Offer", "DECLINED", String.valueOf(report.offers().declinedCount())));
        outcomes.add(List.of("Offer", "EXPIRED", String.valueOf(report.offers().expiredCount())));
        outcomes.add(List.of("Offer", "WITHDRAWN", String.valueOf(report.offers().withdrawnCount())));
        list.add(new Sheet("Interview & Offer Outcomes", outcomes));

        // 6. Hiring Trends
        Map<YearMonth, long[]> monthly = new TreeMap<>();
        for (Application a : apps) {
            if (a.getAppliedAt() != null) {
                long[] c = monthly.computeIfAbsent(YearMonth.from(a.getAppliedAt()), k -> new long[5]);
                c[0]++;
                if ("HIRED".equalsIgnoreCase(a.getStatus())) c[3]++;
                if ("REJECTED".equalsIgnoreCase(a.getStatus())) c[4]++;
            }
        }
        for (Interview i : interviews) {
            if (i.getScheduledAt() != null) {
                monthly.computeIfAbsent(YearMonth.from(i.getScheduledAt()), k -> new long[5])[1]++;
            }
        }
        for (Offer o : offers) {
            if (o.getCreatedAt() != null) {
                monthly.computeIfAbsent(YearMonth.from(o.getCreatedAt()), k -> new long[5])[2]++;
            }
        }
        List<List<String>> trends = new ArrayList<>();
        trends.add(List.of("Month", "Applications", "Interviews", "Offers", "Hires", "Rejections"));
        if (monthly.isEmpty()) {
            trends.add(List.of("No activity in selected scope", "0", "0", "0", "0", "0"));
        } else {
            for (var entry : monthly.entrySet()) {
                long[] c = entry.getValue();
                trends.add(List.of(
                        entry.getKey().toString(),
                        String.valueOf(c[0]),
                        String.valueOf(c[1]),
                        String.valueOf(c[2]),
                        String.valueOf(c[3]),
                        String.valueOf(c[4])
                ));
            }
        }
        list.add(new Sheet("Hiring Trends", trends));

        return list;
    }

    private byte[] renderPdf(
            String scopeLabel,
            String filterJobLabel,
            LocalDate fromDate,
            LocalDate toDate,
            OperationalReportResponse report,
            List<Company> companies,
            List<Application> apps,
            List<Interview> interviews,
            List<Offer> offers,
            long rejectionsCount
    ) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            PDPageContentStream cs = new PDPageContentStream(doc, page);
            float margin = 42f;
            float pageWidth = page.getMediaBox().getWidth();
            float y = page.getMediaBox().getHeight() - margin;

            // Header Banner
            cs.setNonStrokingColor(new Color(30, 41, 59));
            cs.addRect(margin, y - 54, pageWidth - 2 * margin, 54);
            cs.fill();

            cs.beginText();
            cs.setNonStrokingColor(Color.WHITE);
            cs.setFont(fontBold, 15);
            cs.newLineAtOffset(margin + 14, y - 24);
            cs.showText("TalentPulse ATS - Platform-Wide Analytics Report");
            cs.setFont(fontRegular, 9.5f);
            cs.newLineAtOffset(0, -16);
            String dateRange = (fromDate != null ? fromDate.format(DATE_FMT) : "All")
                    + " to " + (toDate != null ? toDate.format(DATE_FMT) : "All");
            cs.showText(sanitizePdfText("Scope: " + scopeLabel + " | Job: " + filterJobLabel
                    + " | Dates: " + dateRange + " | Generated: " + LocalDate.now(IST_ZONE).format(DATE_FMT) + " IST"));
            cs.endText();
            y -= 74;

            // KPI Summary Section
            y = drawSectionHeading(cs, fontBold, margin, y, "Executive KPIs");
            String[][] kpis = {
                    {"Companies", String.valueOf(companies.size()), "Jobs In Scope", String.valueOf(report.totalJobsInScope())},
                    {"Open Jobs", String.valueOf(report.openJobsInScope()), "Applications", String.valueOf(report.totalApplications())},
                    {"Interviews", String.valueOf(interviews.size()), "Offers Issued", String.valueOf(report.offers().issuedCount())},
                    {"Hired", String.valueOf(report.timeToHire().totalHiredApplications()), "Rejected", String.valueOf(rejectionsCount)},
                    {"Avg Time to Hire",
                            report.timeToHire().averageDays() != null ? report.timeToHire().averageDays() + " days" : "N/A",
                            "Offer Acceptance",
                            report.offers().acceptanceRateRespondedPercent() != null ? report.offers().acceptanceRateRespondedPercent() + "%" : "N/A"}
            };
            for (String[] row : kpis) {
                cs.beginText();
                cs.setNonStrokingColor(new Color(51, 65, 85));
                cs.setFont(fontBold, 9.5f);
                cs.newLineAtOffset(margin, y);
                cs.showText(sanitizePdfText(row[0] + ": "));
                cs.setFont(fontRegular, 9.5f);
                cs.showText(sanitizePdfText(row[1]));
                cs.endText();

                cs.beginText();
                cs.setNonStrokingColor(new Color(51, 65, 85));
                cs.setFont(fontBold, 9.5f);
                cs.newLineAtOffset(margin + 250, y);
                cs.showText(sanitizePdfText(row[2] + ": "));
                cs.setFont(fontRegular, 9.5f);
                cs.showText(sanitizePdfText(row[3]));
                cs.endText();
                y -= 15;
            }
            y -= 10;

            // Chart 1: Pipeline Volume Bar Chart
            y = drawSectionHeading(cs, fontBold, margin, y, "Application Pipeline Volume (Chart)");
            long maxStage = Math.max(1, report.pipelineVolume().stream().mapToLong(OperationalReportResponse.PipelineVolumeItem::count).max().orElse(1));
            float barAreaWidth = 230f;
            if (report.pipelineVolume().isEmpty()) {
                y = drawTextLine(cs, fontRegular, margin, y, "No pipeline data in selected scope.");
            } else {
                for (var stage : report.pipelineVolume()) {
                    float barWidth = Math.max(2f, (stage.count() / (float) maxStage) * barAreaWidth);
                    cs.beginText();
                    cs.setNonStrokingColor(new Color(30, 41, 59));
                    cs.setFont(fontRegular, 9f);
                    cs.newLineAtOffset(margin, y);
                    cs.showText(sanitizePdfText(stage.stage()));
                    cs.endText();

                    cs.setNonStrokingColor(new Color(79, 70, 229));
                    cs.addRect(margin + 115, y - 2, barWidth, 10);
                    cs.fill();

                    cs.beginText();
                    cs.setNonStrokingColor(new Color(51, 65, 85));
                    cs.setFont(fontRegular, 9f);
                    cs.newLineAtOffset(margin + 355, y);
                    cs.showText(sanitizePdfText(stage.count() + " (" + stage.percentageOfTotal() + "%)"));
                    cs.endText();
                    y -= 16;
                }
            }
            y -= 10;

            // Chart 2: Interview Outcomes Bar Chart
            y = drawSectionHeading(cs, fontBold, margin, y, "Interview Outcomes (Chart)");
            long maxInt = 1;
            for (InterviewStatus st : InterviewStatus.values()) {
                long c = interviews.stream().filter(i -> i.getStatus() == st).count();
                if (c > maxInt) maxInt = c;
            }
            for (InterviewStatus st : InterviewStatus.values()) {
                long c = interviews.stream().filter(i -> i.getStatus() == st).count();
                float barWidth = Math.max(2f, (c / (float) maxInt) * barAreaWidth);
                cs.beginText();
                cs.setNonStrokingColor(new Color(30, 41, 59));
                cs.setFont(fontRegular, 9f);
                cs.newLineAtOffset(margin, y);
                cs.showText(st.name());
                cs.endText();

                cs.setNonStrokingColor(st == InterviewStatus.CANCELLED ? new Color(225, 29, 72) : new Color(16, 185, 129));
                cs.addRect(margin + 115, y - 2, barWidth, 10);
                cs.fill();

                cs.beginText();
                cs.setNonStrokingColor(new Color(51, 65, 85));
                cs.setFont(fontRegular, 9f);
                cs.newLineAtOffset(margin + 355, y);
                cs.showText(String.valueOf(c));
                cs.endText();
                y -= 15;
            }
            y -= 12;

            // Company Activity Summary
            if (y < 140) {
                cs.close();
                page = new PDPage(PDRectangle.A4);
                doc.addPage(page);
                cs = new PDPageContentStream(doc, page);
                y = page.getMediaBox().getHeight() - margin;
            }
            y = drawSectionHeading(cs, fontBold, margin, y, "Company Activity Summary");
            if (companies.isEmpty()) {
                y = drawTextLine(cs, fontRegular, margin, y, "No companies in selected scope.");
            } else {
                for (Company c : companies) {
                    if (y < 60) {
                        cs.close();
                        page = new PDPage(PDRectangle.A4);
                        doc.addPage(page);
                        cs = new PDPageContentStream(doc, page);
                        y = page.getMediaBox().getHeight() - margin;
                    }
                    long cApps = apps.stream().filter(a -> a.getJob().getCompany().getId().equals(c.getId())).count();
                    long cHired = apps.stream()
                            .filter(a -> a.getJob().getCompany().getId().equals(c.getId()) && "HIRED".equalsIgnoreCase(a.getStatus()))
                            .count();
                    long cOffers = offers.stream().filter(o -> o.getApplication().getJob().getCompany().getId().equals(c.getId())).count();
                    y = drawTextLine(cs, fontRegular, margin, y,
                            c.getName() + " (#" + c.getId() + ", " + (c.isActive() ? "Active" : "Suspended") + ") - Apps: "
                                    + cApps + ", Offers: " + cOffers + ", Hired: " + cHired);
                }
            }

            cs.close();
            doc.save(baos);
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to build PDF analytics report", ex);
        }
    }

    private static float drawSectionHeading(PDPageContentStream cs, PDType1Font fontBold, float x, float y, String title) throws IOException {
        cs.beginText();
        cs.setNonStrokingColor(new Color(15, 23, 42));
        cs.setFont(fontBold, 11.5f);
        cs.newLineAtOffset(x, y);
        cs.showText(sanitizePdfText(title));
        cs.endText();
        return y - 16;
    }

    private static float drawTextLine(PDPageContentStream cs, PDType1Font font, float x, float y, String text) throws IOException {
        cs.beginText();
        cs.setNonStrokingColor(new Color(51, 65, 85));
        cs.setFont(font, 9f);
        cs.newLineAtOffset(x, y);
        cs.showText(sanitizePdfText(text));
        cs.endText();
        return y - 14;
    }

    private static String sanitizePdfText(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            sb.append(c >= 32 && c <= 126 ? c : ' ');
        }
        return sb.toString();
    }

    private static boolean isWithinRange(LocalDateTime ts, LocalDate fromDate, LocalDate toDate) {
        if (ts == null) return fromDate == null && toDate == null;
        LocalDate d = ts.toLocalDate();
        if (fromDate != null && d.isBefore(fromDate)) return false;
        return toDate == null || !d.isAfter(toDate);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
