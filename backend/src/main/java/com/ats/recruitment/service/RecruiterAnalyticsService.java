package com.ats.recruitment.service;

import com.ats.recruitment.dto.response.RecruiterAnalyticsResponse;
import com.ats.recruitment.entity.Application;
import com.ats.recruitment.entity.ApplicationStatusHistory;
import com.ats.recruitment.entity.Job;
import com.ats.recruitment.entity.JobStatus;
import com.ats.recruitment.exception.BadRequestException;
import com.ats.recruitment.repository.ApplicationRepository;
import com.ats.recruitment.repository.ApplicationStatusHistoryRepository;
import com.ats.recruitment.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Computes role-scoped recruiter & admin analytics (open jobs, stage funnel,
 * application trends, average time to hire, and recent activity).
 */
@Service
public class RecruiterAnalyticsService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationStatusHistoryRepository historyRepository;
    private final JobService jobService;
    private final SystemSettingsService systemSettingsService;

    public RecruiterAnalyticsService(
            ApplicationRepository applicationRepository,
            ApplicationStatusHistoryRepository historyRepository,
            JobService jobService,
            SystemSettingsService systemSettingsService
    ) {
        this.applicationRepository = applicationRepository;
        this.historyRepository = historyRepository;
        this.jobService = jobService;
        this.systemSettingsService = systemSettingsService;
    }

    @Transactional(readOnly = true)
    public RecruiterAnalyticsResponse getAnalytics(
            AuthenticatedUser currentUser,
            Long jobIdFilter,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("From date cannot be after To date.");
        }

        List<Job> scopedJobs = resolveScopedJobs(currentUser, jobIdFilter);

        long totalJobs = scopedJobs.size();
        long openJobs = scopedJobs.stream().filter(j -> j.getStatus() == JobStatus.OPEN).count();
        long draftJobs = scopedJobs.stream().filter(j -> j.getStatus() == JobStatus.DRAFT).count();
        long closedJobs = scopedJobs.stream().filter(j -> j.getStatus() == JobStatus.CLOSED).count();
        long archivedJobs = scopedJobs.stream().filter(j -> j.getStatus() == JobStatus.ARCHIVED).count();

        if (scopedJobs.isEmpty()) {
            return emptyReport(totalJobs, openJobs, draftJobs, closedJobs, archivedJobs);
        }

        List<Long> jobIds = scopedJobs.stream().map(job -> job.getId()).toList();
        List<Application> allApps = applicationRepository.findAllByJobIdInOrderByAppliedAtDesc(jobIds);

        List<Application> filteredApps = allApps.stream()
                .filter(app -> isWithinDateRange(app.getAppliedAt(), fromDate, toDate))
                .toList();

        long totalApplications = filteredApps.size();
        long hiredCount = filteredApps.stream().filter(a -> "HIRED".equalsIgnoreCase(a.getStatus())).count();
        long rejectedCount = filteredApps.stream().filter(a -> "REJECTED".equalsIgnoreCase(a.getStatus())).count();

        BigDecimal avgMatch = computeAverageMatch(filteredApps);
        List<RecruiterAnalyticsResponse.StageCount> stageCounts = computeStageCounts(filteredApps);
        List<RecruiterAnalyticsResponse.TrendPoint> trend = computeDailyTrend(filteredApps);

        Map<Long, List<Application>> appsByJobId = new LinkedHashMap<>();
        for (Job job : scopedJobs) {
            appsByJobId.put(job.getId(), new ArrayList<>());
        }
        for (Application app : filteredApps) {
            appsByJobId.computeIfAbsent(app.getJob().getId(), k -> new ArrayList<>()).add(app);
        }

        List<RecruiterAnalyticsResponse.JobMetricItem> jobBreakdown = scopedJobs.stream()
                .map(job -> {
                    List<Application> jApps = appsByJobId.getOrDefault(job.getId(), List.of());
                    long jHired = jApps.stream().filter(a -> "HIRED".equalsIgnoreCase(a.getStatus())).count();
                    return new RecruiterAnalyticsResponse.JobMetricItem(
                            job.getId(),
                            job.getTitle(),
                            job.getStatus(),
                            jApps.size(),
                            jHired,
                            computeAverageMatch(jApps)
                    );
                })
                .toList();

        List<ApplicationStatusHistory> allHistories = new ArrayList<>();
        for (Application app : filteredApps) {
            allHistories.addAll(historyRepository.findAllByApplicationIdOrderByChangedAtAsc(app.getId()));
        }

        Double avgTimeToHireDays = computeAverageTimeToHire(filteredApps, allHistories);

        List<RecruiterAnalyticsResponse.ActivityItem> recentActivity = allHistories.stream()
            .sorted(Comparator.comparing((ApplicationStatusHistory history) -> history.getChangedAt()).reversed())
                .limit(10)
                .map(h -> new RecruiterAnalyticsResponse.ActivityItem(
                        h.getApplication().getId(),
                        h.getApplication().getJob().getId(),
                        h.getApplication().getJob().getTitle(),
                        h.getApplication().getCandidate().getUser().getFullName(),
                        h.getFromStatus(),
                        h.getToStatus(),
                        h.getChangedAt()
                ))
                .toList();

        return new RecruiterAnalyticsResponse(
                totalJobs,
                openJobs,
                draftJobs,
                closedJobs,
                archivedJobs,
                totalApplications,
                hiredCount,
                rejectedCount,
                avgMatch,
                avgTimeToHireDays,
                stageCounts,
                trend,
                jobBreakdown,
                recentActivity
        );
    }

    private List<Job> resolveScopedJobs(AuthenticatedUser currentUser, Long jobIdFilter) {
        if (jobIdFilter != null) {
            Job authorized = jobService.findAuthorizedJob(jobIdFilter, currentUser);
            return List.of(authorized);
        }
        return jobService.listAuthorizedJobEntities(currentUser);
    }

    private List<RecruiterAnalyticsResponse.StageCount> computeStageCounts(List<Application> apps) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String stage : systemSettingsService.getPipelineStages()) {
            counts.put(stage, 0L);
        }
        for (Application app : apps) {
            String stage = app.getStatus() != null ? app.getStatus().toUpperCase() : "APPLIED";
            counts.put(stage, counts.getOrDefault(stage, 0L) + 1L);
        }
        return counts.entrySet().stream()
                .map(e -> new RecruiterAnalyticsResponse.StageCount(e.getKey(), e.getValue()))
                .toList();
    }

    private List<RecruiterAnalyticsResponse.TrendPoint> computeDailyTrend(List<Application> apps) {
        Map<LocalDate, Long> byDate = new TreeMap<>();
        for (Application app : apps) {
            if (app.getAppliedAt() != null) {
                LocalDate appliedDate = app.getAppliedAt().toLocalDate();
                byDate.put(appliedDate, byDate.getOrDefault(appliedDate, 0L) + 1L);
            }
        }
        return byDate.entrySet().stream()
                .map(e -> new RecruiterAnalyticsResponse.TrendPoint(e.getKey(), e.getValue()))
                .toList();
    }

    private static BigDecimal computeAverageMatch(List<Application> apps) {
        if (apps.isEmpty()) {
            return null;
        }
        BigDecimal sum = apps.stream()
                .map(a -> a.getMatchPercentage() != null ? a.getMatchPercentage() : BigDecimal.ZERO)
            .reduce(BigDecimal.ZERO, (sumSoFar, match) -> sumSoFar.add(match));
        return sum.divide(BigDecimal.valueOf(apps.size()), 1, RoundingMode.HALF_UP);
    }

    private static Double computeAverageTimeToHire(
            List<Application> apps,
            List<ApplicationStatusHistory> histories
    ) {
        Map<Long, LocalDateTime> hiredAtByApp = new LinkedHashMap<>();
        for (ApplicationStatusHistory h : histories) {
            if ("HIRED".equalsIgnoreCase(h.getToStatus())) {
                hiredAtByApp.put(h.getApplication().getId(), h.getChangedAt());
            }
        }

        List<Double> daysList = new ArrayList<>();
        for (Application app : apps) {
            if ("HIRED".equalsIgnoreCase(app.getStatus()) && app.getAppliedAt() != null) {
                LocalDateTime hiredTime = hiredAtByApp.getOrDefault(app.getId(), app.getUpdatedAt());
                if (hiredTime != null && !hiredTime.isBefore(app.getAppliedAt())) {
                    double hours = Duration.between(app.getAppliedAt(), hiredTime).toMinutes() / 60.0;
                    daysList.add(hours / 24.0);
                }
            }
        }
        if (daysList.isEmpty()) {
            return null;
        }
        double avg = daysList.stream().mapToDouble(value -> value == null ? 0.0 : value).average().orElse(0.0);
        return Math.round(avg * 10.0) / 10.0;
    }

    private static boolean isWithinDateRange(LocalDateTime timestamp, LocalDate fromDate, LocalDate toDate) {
        if (timestamp == null) return false;
        LocalDate date = timestamp.toLocalDate();
        return (fromDate == null || !date.isBefore(fromDate))
                && (toDate == null || !date.isAfter(toDate));
    }

    private RecruiterAnalyticsResponse emptyReport(
            long totalJobs, long openJobs, long draftJobs, long closedJobs, long archivedJobs
    ) {
        List<RecruiterAnalyticsResponse.StageCount> emptyStages = systemSettingsService.getPipelineStages().stream()
                .map(s -> new RecruiterAnalyticsResponse.StageCount(s, 0L))
                .toList();
        return new RecruiterAnalyticsResponse(
                totalJobs, openJobs, draftJobs, closedJobs, archivedJobs,
                0L, 0L, 0L, null, null,
                emptyStages, List.of(), List.of(), List.of()
        );
    }
}
