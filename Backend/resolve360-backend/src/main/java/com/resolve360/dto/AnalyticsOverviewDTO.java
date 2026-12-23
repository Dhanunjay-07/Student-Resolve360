package com.resolve360.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsOverviewDTO {

    private SummaryDTO summary;
    private List<MonthlyTrendDTO> monthlyTrends;
    private List<DepartmentDistributionDTO> departmentDistribution;
    private FirstResponseMetricsDTO firstResponse;
    private SlaMetricsDTO sla;
    private FiltersDTO filters;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SummaryDTO {
        private long totalRequests;
        private long submitted;
        private long analyzing;
        private long assigned;
        private long inProgress;
        private long waiting;
        private long resolved;
        private long closed;
        private long escalated;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyTrendDTO {
        private String month;
        private long submitted;
        private Long resolved;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DepartmentDistributionDTO {
        private Long departmentId;
        private String departmentName;
        private long requestCount;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FirstResponseMetricsDTO {
        private Double averageHours;
        private long sampleCount;
        private String unit;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SlaMetricsDTO {
        private long eligibleResolvedCount;
        private long resolvedWithinSlaCount;
        private long resolvedBeyondSlaCount;
        private Double compliancePercentage;
        private long overdueOpenCount;
        private long withinSlaOpenCount;
        private int defaultSlaHours;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FiltersDTO {
        private Long departmentId;
        private String scope;
    }
}
