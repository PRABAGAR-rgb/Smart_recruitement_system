package com.ats.recruitment.service;

import com.ats.recruitment.dto.response.OperationalReportResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.Interview;
import com.ats.recruitment.entity.InterviewStatus;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.entity.Offer;
import com.ats.recruitment.entity.OfferStatus;
import com.ats.recruitment.entity.Recruiter;
import com.ats.recruitment.entity.Role;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.exception.ResourceNotFoundException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.repository.InterviewRepository;
import com.ats.recruitment.repository.JobRepository;
import com.ats.recruitment.repository.OfferRepository;
import com.ats.recruitment.repository.RecruiterRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Computes role-scoped operational reports (pipeline volume, time in stage,
 * time to hire, offer acceptance rates, and job activity).
 */
@Service
public class OperationalReportService {

    private final JobRepository jobRepository;
    private final RecruiterRepository recruiterRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final InterviewRepository interviewRepository;
    private final OfferRepository offerRepository;
    private final JobService jobService;
    private final SystemSettingsService settingsService;

    public OperationalReportService(
            JobRepository jobRepository,
            RecruiterRepository recruiterRepository,
            ApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository historyRepository,
            InterviewRepository interviewRepository,
            OfferRepository offerRepository,
            JobService jobService,
            SystemSettingsService settingsService
    ) {
        this.jobRepository = jobRepository;
        this.recruiterRepository = recruiterRepository;
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.interviewRepository = interviewRepository;
        this.offerRepository = offerRepository;
        this.jobService = jobService;
        this.settingsService = settingsService;
    }

    @Transactional(readOnly = true)
    public OperationalReportResponse getOperationalReport(
            AuthenticatedUser currentUser,
            Long jobIdFilter,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("From date cannot be after To date.");
        }

        List<Job> scopedJobs = resolveScopedJobs(currentUser, jobIdFilter);
        String scopeLabel;
        if (currentUser.getRole().isPlatformAdmin()) {
            scopeLabel = "Platform-wide (Super Admin)";
        } else if (currentUser.getRole() == Role.COMPANY_ADMIN) {
            scopeLabel = "Company-wide (Company Admin)";
        } else {
            scopeLabel = "Assigned Jobs (Recruiter)";
        }

        long totalJobs = scopedJobs.size();
        long openJobs = scopedJobs.stream().filter(j -> j.getStatus() == JobStatus.OPEN).count();
        List<String> configuredStages = settingsService.getPipelineStages();

        if (scopedJobs.isEmpty()) {
            return emptyReport(scopeLabel, fromDate, toDate, totalJobs, openJobs, configuredStages);
        }

        List<Long> jobIds = scopedJobs.stream().map(Job::getId).toList();
        List<Application> allApps = applicationRepository.findAllByJobIdInOrderByAppliedAtDesc(jobIds);
        List<Application> filteredApps = allApps.stream()
                .filter(app -> isWithinDateRange(app.getAppliedAt(), fromDate, toDate))
                .toList();

        List<Interview> filteredInterviews = interviewRepository.findAllByApplicationJobIdIn(jobIds).stream()
                .filter(iv -> iv.getStatus() != InterviewStatus.CANCELLED)
                .filter(iv -> isWithinDateRange(
                        iv.getCreatedAt() != null ? iv.getCreatedAt() : iv.getScheduledAt(),
                        fromDate, toDate))
                .toList();

        List<Offer> filteredOffers = offerRepository.findAllByApplicationJobIdIn(jobIds).stream()
                .filter(o -> isWithinDateRange(
                        o.getSentAt() != null ? o.getSentAt() : o.getCreatedAt(),
                        fromDate, toDate))
                .toList();

        List<OperationalReportResponse.PipelineVolumeItem> volume = computePipelineVolume(
                filteredApps, configuredStages
        );

        Map<Long, List<ApplicationStatusHistory>> historiesByAppId = new LinkedHashMap<>();
        for (Application app : filteredApps) {
            historiesByAppId.put(
                    app.getId(),
                    historyRepository.findAllByApplicationIdOrderByChangedAtAsc(app.getId())
            );
        }

        List<OperationalReportResponse.StageDurationItem> stageDurations = computeStageDurations(
                filteredApps, historiesByAppId, configuredStages
        );
        OperationalReportResponse.TimeToHireSummary timeToHire = computeTimeToHire(
                filteredApps, historiesByAppId
        );
        OperationalReportResponse.OfferSummary offerSummary = computeOfferSummary(filteredOffers);
        List<OperationalReportResponse.JobActivityItem> jobActivity = computeJobActivity(
                scopedJobs, filteredApps, filteredInterviews, filteredOffers
        );

        return new OperationalReportResponse(
                scopeLabel,
                fromDate,
                toDate,
                totalJobs,
                openJobs,
                filteredApps.size(),
                volume,
                stageDurations,
                timeToHire,
                offerSummary,
                jobActivity
        );
    }

    private List<Job> resolveScopedJobs(AuthenticatedUser currentUser, Long jobIdFilter) {
        if (jobIdFilter != null) {
            return List.of(jobService.findAuthorizedJob(jobIdFilter, currentUser));
        }
        return jobService.listAuthorizedJobEntities(currentUser);
    }

    private static List<OperationalReportResponse.PipelineVolumeItem> computePipelineVolume(
            List<Application> apps,
            List<String> configuredStages
    ) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String stage : configuredStages) {
            counts.put(stage, 0L);
        }
        for (Application app : apps) {
            String stage = app.getStatus() != null
                    ? app.getStatus().trim().toUpperCase(Locale.ROOT)
                    : "APPLIED";
            counts.merge(stage, 1L, Long::sum);
        }

        long total = apps.size();
        return counts.entrySet().stream()
                .map(entry -> new OperationalReportResponse.PipelineVolumeItem(
                        entry.getKey(),
                        entry.getValue(),
                        total == 0 ? 0.0 : round1((entry.getValue() * 100.0) / total)
                ))
                .toList();
    }

    private static List<OperationalReportResponse.StageDurationItem> computeStageDurations(
            List<Application> apps,
            Map<Long, List<ApplicationStatusHistory>> historiesByAppId,
            List<String> configuredStages
    ) {
        Map<String, List<Double>> durationsByStage = new LinkedHashMap<>();
        for (String stage : configuredStages) {
            durationsByStage.put(stage, new ArrayList<>());
        }

        for (Application app : apps) {
            List<ApplicationStatusHistory> rawHistory = historiesByAppId.getOrDefault(app.getId(), List.of());
            List<ApplicationStatusHistory> transitions = rawHistory.stream()
                    .filter(h -> h.getChangedAt() != null && h.getToStatus() != null)
                    .filter(h -> h.getFromStatus() == null || !h.getFromStatus().equalsIgnoreCase(h.getToStatus()))
                    .sorted(Comparator.comparing(ApplicationStatusHistory::getChangedAt))
                    .toList();

            for (int i = 0; i < transitions.size() - 1; i++) {
                ApplicationStatusHistory current = transitions.get(i);
                ApplicationStatusHistory next = transitions.get(i + 1);
                if (!next.getChangedAt().isBefore(current.getChangedAt())) {
                    double days = Duration.between(current.getChangedAt(), next.getChangedAt()).toMinutes() / (60.0 * 24.0);
                    String stageKey = current.getToStatus().trim().toUpperCase(Locale.ROOT);
                    durationsByStage.computeIfAbsent(stageKey, k -> new ArrayList<>()).add(days);
                }
            }
        }

        return durationsByStage.entrySet().stream()
                .map(entry -> {
                    List<Double> values = entry.getValue();
                    if (values.isEmpty()) {
                        return new OperationalReportResponse.StageDurationItem(entry.getKey(), 0L, null, null, null);
                    }
                    double sum = values.stream().mapToDouble(Double::doubleValue).sum();
                    double min = values.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
                    double max = values.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
                    return new OperationalReportResponse.StageDurationItem(
                            entry.getKey(),
                            values.size(),
                            round1(sum / values.size()),
                            round1(min),
                            round1(max)
                    );
                })
                .toList();
    }

    private static OperationalReportResponse.TimeToHireSummary computeTimeToHire(
            List<Application> apps,
            Map<Long, List<ApplicationStatusHistory>> historiesByAppId
    ) {
        List<Application> hiredApps = apps.stream()
                .filter(a -> "HIRED".equalsIgnoreCase(a.getStatus()))
                .toList();

        List<Double> durations = new ArrayList<>();
        for (Application app : hiredApps) {
            if (app.getAppliedAt() == null) {
                continue;
            }
            LocalDateTime hiredAt = historiesByAppId.getOrDefault(app.getId(), List.of()).stream()
                    .filter(h -> "HIRED".equalsIgnoreCase(h.getToStatus()) && h.getChangedAt() != null)
                    .map(ApplicationStatusHistory::getChangedAt)
                    .max(LocalDateTime::compareTo)
                    .orElse(app.getUpdatedAt());

            if (hiredAt != null && !hiredAt.isBefore(app.getAppliedAt())) {
                double days = Duration.between(app.getAppliedAt(), hiredAt).toMinutes() / (60.0 * 24.0);
                durations.add(days);
            }
        }

        if (durations.isEmpty()) {
            return new OperationalReportResponse.TimeToHireSummary(hiredApps.size(), 0L, null, null, null, null);
        }

        Collections.sort(durations);
        double avg = durations.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        int mid = durations.size() / 2;
        double median = durations.size() % 2 == 1
                ? durations.get(mid)
                : (durations.get(mid - 1) + durations.get(mid)) / 2.0;

        return new OperationalReportResponse.TimeToHireSummary(
                hiredApps.size(),
                durations.size(),
                round1(avg),
                round1(median),
                round1(durations.get(0)),
                round1(durations.get(durations.size() - 1))
        );
    }

    private static OperationalReportResponse.OfferSummary computeOfferSummary(List<Offer> offers) {
        long draft = 0;
        long sentPending = 0;
        long accepted = 0;
        long declined = 0;
        long expired = 0;
        long withdrawn = 0;

        for (Offer o : offers) {
            OfferStatus st = o.getStatus();
            if (st == null) continue;
            switch (st) {
                case DRAFT -> draft++;
                case SENT -> sentPending++;
                case ACCEPTED -> accepted++;
                case DECLINED -> declined++;
                case EXPIRED -> expired++;
                case WITHDRAWN -> withdrawn++;
            }
        }

        long responded = accepted + declined;
        long issued = sentPending + accepted + declined + expired + withdrawn;
        Double rateResponded = responded > 0 ? round1((accepted * 100.0) / responded) : null;
        Double rateIssued = issued > 0 ? round1((accepted * 100.0) / issued) : null;

        return new OperationalReportResponse.OfferSummary(
                offers.size(),
                draft,
                sentPending,
                accepted,
                declined,
                expired,
                withdrawn,
                responded,
                issued,
                rateResponded,
                rateIssued
        );
    }

    private static List<OperationalReportResponse.JobActivityItem> computeJobActivity(
            List<Job> jobs,
            List<Application> apps,
            List<Interview> interviews,
            List<Offer> offers
    ) {
        Map<Long, List<Application>> appsByJob = new LinkedHashMap<>();
        Map<Long, List<Interview>> interviewsByJob = new LinkedHashMap<>();
        Map<Long, List<Offer>> offersByJob = new LinkedHashMap<>();

        for (Application a : apps) {
            appsByJob.computeIfAbsent(a.getJob().getId(), k -> new ArrayList<>()).add(a);
        }
        for (Interview iv : interviews) {
            interviewsByJob.computeIfAbsent(iv.getApplication().getJob().getId(), k -> new ArrayList<>()).add(iv);
        }
        for (Offer o : offers) {
            offersByJob.computeIfAbsent(o.getApplication().getJob().getId(), k -> new ArrayList<>()).add(o);
        }

        LocalDate today = LocalDate.now();
        return jobs.stream()
                .map(job -> {
                    List<Application> jApps = appsByJob.getOrDefault(job.getId(), List.of());
                    List<Interview> jInterviews = interviewsByJob.getOrDefault(job.getId(), List.of());
                    List<Offer> jOffers = offersByJob.getOrDefault(job.getId(), List.of());

                    long activePipeline = jApps.stream()
                            .filter(a -> !"HIRED".equalsIgnoreCase(a.getStatus())
                                    && !"REJECTED".equalsIgnoreCase(a.getStatus()))
                            .count();
                    long hired = jApps.stream()
                            .filter(a -> "HIRED".equalsIgnoreCase(a.getStatus()))
                            .count();
                    long offersIssued = jOffers.stream()
                            .filter(o -> o.getStatus() != OfferStatus.DRAFT)
                            .count();
                    long offersAccepted = jOffers.stream()
                            .filter(o -> o.getStatus() == OfferStatus.ACCEPTED)
                            .count();

                    Long daysOpen = (job.getStatus() == JobStatus.OPEN && job.getCreatedAt() != null)
                            ? Math.max(0L, ChronoUnit.DAYS.between(job.getCreatedAt().toLocalDate(), today))
                            : null;

                    return new OperationalReportResponse.JobActivityItem(
                            job.getId(),
                            job.getTitle(),
                            job.getCompany().getName(),
                            job.getStatus(),
                            job.getCreatedAt(),
                            daysOpen,
                            jApps.size(),
                            activePipeline,
                            jInterviews.size(),
                            offersIssued,
                            offersAccepted,
                            hired
                    );
                })
                .toList();
    }

    private OperationalReportResponse emptyReport(
            String scopeLabel,
            LocalDate fromDate,
            LocalDate toDate,
            long totalJobs,
            long openJobs,
            List<String> configuredStages
    ) {
        List<OperationalReportResponse.PipelineVolumeItem> volume = configuredStages.stream()
                .map(s -> new OperationalReportResponse.PipelineVolumeItem(s, 0L, 0.0))
                .toList();
        List<OperationalReportResponse.StageDurationItem> durations = configuredStages.stream()
                .map(s -> new OperationalReportResponse.StageDurationItem(s, 0L, null, null, null))
                .toList();
        return new OperationalReportResponse(
                scopeLabel,
                fromDate,
                toDate,
                totalJobs,
                openJobs,
                0L,
                volume,
                durations,
                new OperationalReportResponse.TimeToHireSummary(0L, 0L, null, null, null, null),
                new OperationalReportResponse.OfferSummary(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, null, null),
                List.of()
        );
    }

    private static boolean isWithinDateRange(LocalDateTime timestamp, LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null && toDate == null) {
            return true;
        }
        if (timestamp == null) {
            return false;
        }
        LocalDate date = timestamp.toLocalDate();
        if (fromDate != null && date.isBefore(fromDate)) return false;
        return toDate == null || !date.isAfter(toDate);
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
