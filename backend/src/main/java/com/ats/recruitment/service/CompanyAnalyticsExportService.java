package com.ats.recruitment.service;

import com.ats.recruitment.dto.response.OperationalReportResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.Company;
import com.ats.recruitment.entity.CompanyAdmin;
import com.ats.recruitment.entity.Interview;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ForbiddenException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.CompanyAdminRepository;
import com.ats.recruitment.repository.InterviewRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.OfferRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Generates company-scoped CSV and Excel (.xlsx) analytics exports for {@code COMPANY_ADMIN} users.
 */
@Service
public class CompanyAnalyticsExportService {

    private static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final CompanyAdminRepository companyAdminRepository;
    private final RecruiterRepository recruiterRepository;
    private final JobRepository jobRepository;
    private final ApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final OfferRepository offerRepository;
    private final OperationalReportService operationalReportService;

    public CompanyAnalyticsExportService(
            CompanyAdminRepository companyAdminRepository,
            RecruiterRepository recruiterRepository,
            JobRepository jobRepository,
            ApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            OfferRepository offerRepository,
            OperationalReportService operationalReportService
    ) {
        this.companyAdminRepository = companyAdminRepository;
        this.recruiterRepository = recruiterRepository;
        this.jobRepository = jobRepository;
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.offerRepository = offerRepository;
        this.operationalReportService = operationalReportService;
    }

    public record ExportPayload(byte[] bytes, String contentType, String filename) {
    }

    @Transactional(readOnly = true)
    public ExportPayload exportCompanyAnalytics(
            AuthenticatedUser currentUser,
            String format,
            Long jobIdFilter,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        if (currentUser == null || currentUser.getRole() != Role.COMPANY_ADMIN) {
            throw new ForbiddenException("Only Company Admins can export company analytics.");
        }
        String normalizedFormat = format == null ? "csv" : format.trim().toLowerCase(Locale.ROOT);
        if (!normalizedFormat.equals("csv") && !normalizedFormat.equals("xlsx")) {
            throw new BadRequestException("Unsupported export format. Use 'csv' or 'xlsx'.");
        }

        CompanyAdmin admin = companyAdminRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new ForbiddenException("No company profile is linked to this Company Admin account."));
        Company company = admin.getCompany();

        OperationalReportResponse report = operationalReportService.getOperationalReport(
                currentUser, jobIdFilter, fromDate, toDate
        );

        List<Job> companyJobs = jobRepository.findAllByCompanyIdOrderByCreatedAtDesc(company.getId());
        if (jobIdFilter != null) {
            companyJobs = companyJobs.stream()
                    .filter(j -> j.getId().equals(jobIdFilter))
                    .toList();
        }
        List<Long> jobIds = companyJobs.stream().map(Job::getId).toList();
        List<Application> apps = jobIds.isEmpty()
                ? List.of()
                : applicationRepository.findAllByJobIdInOrderByAppliedAtDesc(jobIds).stream()
                .filter(a -> isWithinRange(a.getAppliedAt(), fromDate, toDate))
                .toList();

        List<Interview> interviews = jobIds.isEmpty()
                ? List.of()
                : interviewRepository.findAllByApplicationJobIdIn(jobIds).stream()
                .filter(i -> isWithinRange(i.getScheduledAt(), fromDate, toDate))
                .toList();
        List<Offer> offers = jobIds.isEmpty()
                ? List.of()
                : offerRepository.findAllByApplicationJobIdIn(jobIds).stream()
                .filter(o -> isWithinRange(o.getCreatedAt(), fromDate, toDate))
                .toList();

        List<Recruiter> recruiters = recruiterRepository.findAllByCompanyIdOrderByUserFullNameAsc(company.getId());

        ExportSheets sheets = buildSheets(company, report, companyJobs, apps, interviews, offers, recruiters, fromDate, toDate);
        String dateStamp = LocalDate.now(IST_ZONE).format(DATE_FMT);
        String slug = sanitizeSlug(company.getName());

        if (normalizedFormat.equals("xlsx")) {
            byte[] xlsxBytes = renderXlsx(sheets);
            return new ExportPayload(
                    xlsxBytes,
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    slug + "-analytics-" + dateStamp + ".xlsx"
            );
        }

        byte[] csvBytes = renderCsv(sheets);
        return new ExportPayload(
                csvBytes,
                "text/csv; charset=UTF-8",
                slug + "-analytics-" + dateStamp + ".csv"
        );
    }

    private record ExportSheets(List<Sheet> sheets) {
    }

    private record Sheet(String name, List<List<String>> rows) {
    }

    private ExportSheets buildSheets(
            Company company,
            OperationalReportResponse report,
            List<Job> jobs,
            List<Application> apps,
            List<Interview> interviews,
            List<Offer> offers,
            List<Recruiter> recruiters,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        List<Sheet> list = new ArrayList<>();

        // 1. Summary & KPIs
        List<List<String>> summary = new ArrayList<>();
        summary.add(List.of("Metric", "Value"));
        summary.add(List.of("Company", company.getName()));
        summary.add(List.of("Export Date (IST)", LocalDate.now(IST_ZONE).format(DATE_FMT)));
        summary.add(List.of("Filter From Date", fromDate != null ? fromDate.format(DATE_FMT) : "All"));
        summary.add(List.of("Filter To Date", toDate != null ? toDate.format(DATE_FMT) : "All"));
        summary.add(List.of("Total Jobs In Scope", String.valueOf(report.totalJobsInScope())));
        summary.add(List.of("Open Jobs In Scope", String.valueOf(report.openJobsInScope())));
        summary.add(List.of("Total Applications", String.valueOf(report.totalApplications())));
        summary.add(List.of("Total Interviews", String.valueOf(interviews.size())));
        summary.add(List.of("Total Offers", String.valueOf(report.offers().totalOffers())));
        summary.add(List.of("Offers Accepted", String.valueOf(report.offers().acceptedCount())));
        summary.add(List.of("Offer Acceptance Rate (Responded %)",
                report.offers().acceptanceRateRespondedPercent() != null
                        ? String.valueOf(report.offers().acceptanceRateRespondedPercent()) : "N/A"));
        summary.add(List.of("Total Hired Applications", String.valueOf(report.timeToHire().totalHiredApplications())));
        summary.add(List.of("Average Time to Hire (Days)",
                report.timeToHire().averageDays() != null ? String.valueOf(report.timeToHire().averageDays()) : "N/A"));
        summary.add(List.of("Median Time to Hire (Days)",
                report.timeToHire().medianDays() != null ? String.valueOf(report.timeToHire().medianDays()) : "N/A"));
        list.add(new Sheet("Summary", summary));

        // 2. Pipeline & Stage Dwell
        List<List<String>> pipeline = new ArrayList<>();
        pipeline.add(List.of("Stage", "Applications", "Share (%)", "Completed Transitions", "Avg Days", "Min Days", "Max Days"));
        Map<String, OperationalReportResponse.StageDurationItem> dwellByStage = new LinkedHashMap<>();
        for (var d : report.timeInStage()) {
            dwellByStage.put(d.stage(), d);
        }
        if (report.pipelineVolume().isEmpty()) {
            pipeline.add(List.of("No applications in selected range", "0", "0", "0", "N/A", "N/A", "N/A"));
        } else {
            for (var p : report.pipelineVolume()) {
                var d = dwellByStage.get(p.stage());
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
        list.add(new Sheet("Pipeline Stages", pipeline));

        // 3. Job Openings & Statuses
        List<List<String>> jobRows = new ArrayList<>();
        jobRows.add(List.of("Job ID", "Title", "Status", "Created Date", "Days Open", "Applications", "Active Pipeline", "Interviews", "Offers Issued", "Offers Accepted", "Hired"));
        if (report.jobActivity().isEmpty()) {
            jobRows.add(List.of("-", "No job openings in selected filter", "-", "-", "-", "0", "0", "0", "0", "0", "0"));
        } else {
            for (var j : report.jobActivity()) {
                jobRows.add(List.of(
                        String.valueOf(j.jobId()),
                        safe(j.title()),
                        j.status() != null ? j.status().name() : "",
                        j.createdAt() != null ? j.createdAt().toLocalDate().format(DATE_FMT) : "",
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
        list.add(new Sheet("Job Openings", jobRows));

        // 4. Interview & Offer Outcomes
        List<List<String>> outcomes = new ArrayList<>();
        outcomes.add(List.of("Category", "Outcome / Status", "Count"));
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

        // 5. Recruiter Activity
        List<List<String>> recruiterRows = new ArrayList<>();
        recruiterRows.add(List.of("Recruiter Name", "Account Status", "Assigned Jobs", "Open Jobs", "Applications", "Interviews", "Offers", "Hired"));
        if (recruiters.isEmpty()) {
            recruiterRows.add(List.of("No recruiters in company", "-", "0", "0", "0", "0", "0", "0"));
        } else {
            for (Recruiter r : recruiters) {
                List<Job> rJobs = jobs.stream()
                        .filter(j -> j.getRecruiter() != null && j.getRecruiter().getId().equals(r.getId()))
                        .toList();
                var rJobIds = rJobs.stream().map(Job::getId).collect(java.util.stream.Collectors.toSet());
                long openJobs = rJobs.stream().filter(j -> j.getStatus() == JobStatus.OPEN).count();
                List<Application> rApps = apps.stream()
                        .filter(a -> rJobIds.contains(a.getJob().getId()))
                        .toList();
                var rAppIds = rApps.stream().map(Application::getId).collect(java.util.stream.Collectors.toSet());
                long rInterviews = interviews.stream().filter(i -> rAppIds.contains(i.getApplication().getId())).count();
                long rOffers = offers.stream().filter(o -> rAppIds.contains(o.getApplication().getId())).count();
                long rHires = rApps.stream().filter(a -> "HIRED".equalsIgnoreCase(a.getStatus())).count();
                recruiterRows.add(List.of(
                        safe(r.getUser().getFullName()),
                        r.getUser().isActive() ? "ACTIVE" : "DEACTIVATED",
                        String.valueOf(rJobs.size()),
                        String.valueOf(openJobs),
                        String.valueOf(rApps.size()),
                        String.valueOf(rInterviews),
                        String.valueOf(rOffers),
                        String.valueOf(rHires)
                ));
            }
        }
        list.add(new Sheet("Recruiter Activity", recruiterRows));

        // 6. Monthly Hiring Trends
        Map<YearMonth, long[]> monthly = new TreeMap<>();
        for (Application a : apps) {
            if (a.getAppliedAt() != null) {
                YearMonth ym = YearMonth.from(a.getAppliedAt());
                long[] counts = monthly.computeIfAbsent(ym, k -> new long[4]);
                counts[0]++;
                if ("HIRED".equalsIgnoreCase(a.getStatus())) {
                    counts[3]++;
                }
            }
        }
        for (Interview i : interviews) {
            if (i.getScheduledAt() != null) {
                YearMonth ym = YearMonth.from(i.getScheduledAt());
                monthly.computeIfAbsent(ym, k -> new long[4])[1]++;
            }
        }
        for (Offer o : offers) {
            if (o.getCreatedAt() != null) {
                YearMonth ym = YearMonth.from(o.getCreatedAt());
                monthly.computeIfAbsent(ym, k -> new long[4])[2]++;
            }
        }
        List<List<String>> trends = new ArrayList<>();
        trends.add(List.of("Month", "Applications", "Interviews", "Offers", "Hires"));
        if (monthly.isEmpty()) {
            trends.add(List.of("No activity in selected range", "0", "0", "0", "0"));
        } else {
            for (var entry : monthly.entrySet()) {
                long[] c = entry.getValue();
                trends.add(List.of(
                        entry.getKey().toString(),
                        String.valueOf(c[0]),
                        String.valueOf(c[1]),
                        String.valueOf(c[2]),
                        String.valueOf(c[3])
                ));
            }
        }
        list.add(new Sheet("Hiring Trends", trends));

        return new ExportSheets(list);
    }

    private byte[] renderCsv(ExportSheets exportSheets) {
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // UTF-8 BOM for Excel compatibility
        for (int s = 0; s < exportSheets.sheets().size(); s++) {
            Sheet sheet = exportSheets.sheets().get(s);
            if (s > 0) {
                sb.append("\r\n");
            }
            sb.append(escapeCsv("=== " + sheet.name() + " ===")).append("\r\n");
            for (List<String> row : sheet.rows()) {
                for (int c = 0; c < row.size(); c++) {
                    if (c > 0) sb.append(',');
                    sb.append(escapeCsv(row.get(c)));
                }
                sb.append("\r\n");
            }
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] renderXlsx(ExportSheets exportSheets) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {

            int count = exportSheets.sheets().size();
            writeZipEntry(zip, "[Content_Types].xml", buildContentTypesXml(count));
            writeZipEntry(zip, "_rels/.rels",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                            + "</Relationships>");
            writeZipEntry(zip, "xl/workbook.xml", buildWorkbookXml(exportSheets.sheets()));
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(count));
            writeZipEntry(zip, "xl/styles.xml",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                            + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                            + "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                            + "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>"
                            + "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill>"
                            + "<fill><patternFill patternType=\"gray125\"/></fill></fills>"
                            + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>"
                            + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                            + "<cellXfs count=\"2\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                            + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/></cellXfs>"
                            + "</styleSheet>");

            for (int i = 0; i < count; i++) {
                writeZipEntry(zip, "xl/worksheets/sheet" + (i + 1) + ".xml",
                        buildWorksheetXml(exportSheets.sheets().get(i).rows()));
            }
            zip.finish();
            return baos.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to build Excel workbook", ex);
        }
    }

    private static String buildContentTypesXml(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">");
        sb.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>");
        sb.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>");
        sb.append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>");
        sb.append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        for (int i = 1; i <= sheetCount; i++) {
            sb.append("<Override PartName=\"/xl/worksheets/sheet").append(i)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
        }
        sb.append("</Types>");
        return sb.toString();
    }

    private static String buildWorkbookXml(List<Sheet> sheets) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ");
        sb.append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">");
        sb.append("<sheets>");
        for (int i = 0; i < sheets.size(); i++) {
            String safeName = escapeXml(sheets.get(i).name().replaceAll("[\\\\/?*\\[\\]:]", " "));
            if (safeName.length() > 31) safeName = safeName.substring(0, 31);
            sb.append("<sheet name=\"").append(safeName).append("\" sheetId=\"").append(i + 1)
                    .append("\" r:id=\"rId").append(i + 1).append("\"/>");
        }
        sb.append("</sheets></workbook>");
        return sb.toString();
    }

    private static String buildWorkbookRelsXml(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        for (int i = 1; i <= sheetCount; i++) {
            sb.append("<Relationship Id=\"rId").append(i)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
                    .append(i).append(".xml\"/>");
        }
        sb.append("<Relationship Id=\"rId").append(sheetCount + 1)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>");
        sb.append("</Relationships>");
        return sb.toString();
    }

    private static String buildWorksheetXml(List<List<String>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
        for (int r = 0; r < rows.size(); r++) {
            int rowNum = r + 1;
            sb.append("<row r=\"").append(rowNum).append("\">");
            List<String> cells = rows.get(r);
            for (int c = 0; c < cells.size(); c++) {
                String ref = columnLetters(c) + rowNum;
                String style = r == 0 ? " s=\"1\"" : "";
                sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"").append(style).append(">")
                        .append("<is><t>").append(escapeXml(cells.get(c))).append("</t></is></c>");
            }
            sb.append("</row>");
        }
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static void writeZipEntry(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String columnLetters(int index) {
        StringBuilder sb = new StringBuilder();
        int n = index;
        do {
            sb.insert(0, (char) ('A' + (n % 26)));
            n = (n / 26) - 1;
        } while (n >= 0);
        return sb.toString();
    }

    private static boolean isWithinRange(LocalDateTime ts, LocalDate fromDate, LocalDate toDate) {
        if (ts == null) return fromDate == null && toDate == null;
        LocalDate d = ts.toLocalDate();
        if (fromDate != null && d.isBefore(fromDate)) return false;
        return toDate == null || !d.isAfter(toDate);
    }

    private static String sanitizeSlug(String name) {
        if (name == null || name.isBlank()) return "company";
        String slug = name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return slug.isEmpty() ? "company" : slug;
    }

    private static String escapeCsv(String value) {
        String v = value == null ? "" : value;
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private static String escapeXml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
