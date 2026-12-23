package com.resolve360.service;

import com.resolve360.dto.AnalyticsOverviewDTO;
import com.resolve360.model.User;

public interface AnalyticsService {

    default AnalyticsOverviewDTO getOverview(User viewer, Long departmentId) {
        return getOverview(viewer, departmentId, false);
    }

    AnalyticsOverviewDTO getOverview(User viewer, Long departmentId, Boolean unassigned);
}
