package com.resolve360.service;

import com.resolve360.dto.AnalyticsOverviewDTO;
import com.resolve360.dto.AnalyticsOverviewDTO.DepartmentDistributionDTO;
import com.resolve360.dto.AnalyticsOverviewDTO.FiltersDTO;
import com.resolve360.dto.AnalyticsOverviewDTO.FirstResponseMetricsDTO;
import com.resolve360.dto.AnalyticsOverviewDTO.MonthlyTrendDTO;
import com.resolve360.dto.AnalyticsOverviewDTO.SlaMetricsDTO;
import com.resolve360.dto.AnalyticsOverviewDTO.SummaryDTO;
import com.resolve360.model.Department;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;
import com.resolve360.repository.DepartmentRepository;
import com.resolve360.repository.RequestLifecycleEventRepository;
import com.resolve360.repository.SupportRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AnalyticsServiceImpl implements AnalyticsService {

    private static final int TREND_MONTH_COUNT = 6;

    private final RequestScopeService requestScopeService;
    private final RequestLifecycleService lifecycleService;
    private final DepartmentRepository departmentRepository;
    private final Clock clock;

    public AnalyticsServiceImpl(
            RequestScopeService requestScopeService,
            RequestLifecycleService lifecycleService,
            DepartmentRepository departmentRepository,
            Clock clock
    ) {
        this.requestScopeService = requestScopeService;
        this.lifecycleService = lifecycleService;
        this.departmentRepository = departmentRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AnalyticsOverviewDTO getOverview(User viewer, Long requestedDepartmentId, Boolean unassigned) {
        RequestScopeService.RequestVisibilityScope scope = requestScopeService.resolveAnalyticsScope(
                viewer,
                requestedDepartmentId,
                Boolean.TRUE.equals(unassigned)
        );

        SummaryDTO summary = buildSummary(scope);
        List<MonthlyTrendDTO> monthlyTrends = buildMonthlyTrends(scope);
        List<DepartmentDistributionDTO> departmentDistribution = buildDepartmentDistribution(scope);
        FirstResponseMetricsDTO firstResponse = buildFirstResponseMetrics(scope);
        SlaMetricsDTO sla = buildSlaMetrics(scope);
        FiltersDTO filters = new FiltersDTO(scope.appliedDepartmentFilterId(), scope.scopeLabel());

        return new AnalyticsOverviewDTO(
                summary,
                monthlyTrends,
                departmentDistribution,
                firstResponse,
                sla,
                filters
        );
    }

    private SummaryDTO buildSummary(RequestScopeService.RequestVisibilityScope scope) {
        EnumMap<SupportRequest.Status, Long> counts = new EnumMap<>(SupportRequest.Status.class);
        for (SupportRequest.Status s : SupportRequest.Status.values()) {
            counts.put(s, 0L);
        }

        for (SupportRequestRepository.StatusCountProjection row :
                requestScopeService.fetchRequestStatusCounts(scope)) {
            if (row.getStatus() != null) {
                counts.put(row.getStatus(), row.getCount());
            }
        }

        long submitted = counts.get(SupportRequest.Status.SUBMITTED);
        long analyzing = counts.get(SupportRequest.Status.ANALYZING);
        long assigned = counts.get(SupportRequest.Status.ASSIGNED);
        long inProgress = counts.get(SupportRequest.Status.IN_PROGRESS);
        long waiting = counts.get(SupportRequest.Status.WAITING);
        long resolved = counts.get(SupportRequest.Status.RESOLVED);
        long closed = counts.get(SupportRequest.Status.CLOSED);
        long escalated = counts.get(SupportRequest.Status.ESCALATED);

        long total = submitted + analyzing + assigned + inProgress
                + waiting + resolved + closed + escalated;

        return new SummaryDTO(
                total,
                submitted,
                analyzing,
                assigned,
                inProgress,
                waiting,
                resolved,
                closed,
                escalated
        );
    }

    private List<MonthlyTrendDTO> buildMonthlyTrends(RequestScopeService.RequestVisibilityScope scope) {
        YearMonth currentMonth = YearMonth.now(clock);
        YearMonth startMonth = currentMonth.minusMonths(TREND_MONTH_COUNT - 1L);
        LocalDateTime startInclusive = startMonth.atDay(1).atStartOfDay();
        LocalDateTime endExclusive = currentMonth.plusMonths(1).atDay(1).atStartOfDay();

        Map<YearMonth, Long> submittedByMonth = new LinkedHashMap<>();
        Map<YearMonth, Long> resolvedByMonth = new LinkedHashMap<>();
        for (int i = 0; i < TREND_MONTH_COUNT; i++) {
            YearMonth ym = startMonth.plusMonths(i);
            submittedByMonth.put(ym, 0L);
            resolvedByMonth.put(ym, 0L);
        }

        for (SupportRequestRepository.MonthlyCountProjection row :
                requestScopeService.fetchMonthlyCreatedCounts(scope, startInclusive, endExclusive)) {
            YearMonth ym = YearMonth.of(row.getYr(), row.getMo());
            if (submittedByMonth.containsKey(ym)) {
                submittedByMonth.put(ym, row.getCount());
            }
        }

        for (RequestLifecycleEventRepository.MonthlyEventCountProjection row :
                requestScopeService.fetchMonthlyResolvedEventCounts(scope, startInclusive, endExclusive)) {
            YearMonth ym = YearMonth.of(row.getYr(), row.getMo());
            if (resolvedByMonth.containsKey(ym)) {
                resolvedByMonth.put(ym, row.getCount());
            }
        }

        return submittedByMonth.entrySet().stream()
                .map(entry -> new MonthlyTrendDTO(
                        entry.getKey().toString(),
                        entry.getValue(),
                        resolvedByMonth.getOrDefault(entry.getKey(), 0L)
                ))
                .toList();
    }

    private List<DepartmentDistributionDTO> buildDepartmentDistribution(
            RequestScopeService.RequestVisibilityScope scope
    ) {
        Map<Long, DepartmentDistributionDTO> byDeptId = new LinkedHashMap<>();

        if (scope.isUnscopedAdmin()) {
            departmentRepository.findAll().stream()
                    .sorted(Comparator.comparing(Department::getId))
                    .forEach(dept -> byDeptId.put(
                            dept.getId(),
                            new DepartmentDistributionDTO(dept.getId(), dept.getDepartmentName(), 0L)
                    ));
        } else if (scope.departmentId() != null) {
            departmentRepository.findById(scope.departmentId())
                    .ifPresent(dept -> byDeptId.put(
                            dept.getId(),
                            new DepartmentDistributionDTO(dept.getId(), dept.getDepartmentName(), 0L)
                    ));
        }

        long unassignedCount = 0L;
        for (SupportRequestRepository.DepartmentCountProjection row :
                requestScopeService.fetchDepartmentCounts(scope)) {
            if (row.getDepartmentId() == null) {
                unassignedCount += row.getRequestCount();
            } else {
                DepartmentDistributionDTO existing = byDeptId.get(row.getDepartmentId());
                if (existing != null) {
                    existing.setRequestCount(row.getRequestCount());
                } else {
                    byDeptId.put(
                            row.getDepartmentId(),
                            new DepartmentDistributionDTO(
                                    row.getDepartmentId(),
                                    row.getDepartmentName(),
                                    row.getRequestCount()
                            )
                    );
                }
            }
        }

        List<DepartmentDistributionDTO> result = new ArrayList<>(byDeptId.values());
        if (scope.isUnscopedAdmin() || scope.unassignedOnly() || unassignedCount > 0L) {
            result.add(new DepartmentDistributionDTO(null, "Unassigned", unassignedCount));
        }
        return result;
    }

    private FirstResponseMetricsDTO buildFirstResponseMetrics(
            RequestScopeService.RequestVisibilityScope scope
    ) {
        List<SupportRequestRepository.FirstResponseTimestampsProjection> samples =
                requestScopeService.fetchFirstResponseTimestamps(scope);

        long validCount = 0L;
        long totalMillis = 0L;
        for (SupportRequestRepository.FirstResponseTimestampsProjection row : samples) {
            if (row.getCreatedAt() != null
                    && row.getFirstRespondedAt() != null
                    && !row.getFirstRespondedAt().isBefore(row.getCreatedAt())) {
                totalMillis += Duration.between(row.getCreatedAt(), row.getFirstRespondedAt()).toMillis();
                validCount++;
            }
        }

        Double averageHours = validCount > 0L
                ? roundOneDecimal(totalMillis / (validCount * 3_600_000.0))
                : null;

        return new FirstResponseMetricsDTO(averageHours, validCount, "HOURS");
    }

    private SlaMetricsDTO buildSlaMetrics(RequestScopeService.RequestVisibilityScope scope) {
        LocalDateTime now = LocalDateTime.now(clock);
        SupportRequestRepository.SlaAggregateProjection agg = requestScopeService.fetchSlaAggregate(scope, now);

        long withinSla = agg != null ? agg.getResolvedWithinSla() : 0L;
        long beyondSla = agg != null ? agg.getResolvedBeyondSla() : 0L;
        long eligibleResolved = withinSla + beyondSla;
        long overdueOpen = agg != null ? agg.getOverdueOpen() : 0L;
        long withinSlaOpen = agg != null ? agg.getWithinSlaOpen() : 0L;

        Double compliancePercentage = eligibleResolved > 0L
                ? roundOneDecimal((withinSla * 100.0) / eligibleResolved)
                : null;

        Department scopedDept = scope.departmentId() != null
                ? departmentRepository.findById(scope.departmentId()).orElse(null)
                : null;
        int defaultSlaHours = lifecycleService.resolveEffectiveDefaultSlaHours(scopedDept);

        return new SlaMetricsDTO(
                eligibleResolved,
                withinSla,
                beyondSla,
                compliancePercentage,
                overdueOpen,
                withinSlaOpen,
                defaultSlaHours
        );
    }

    private static double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
