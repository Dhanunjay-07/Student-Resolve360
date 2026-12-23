
package com.resolve360.service;

import com.resolve360.dto.DashboardResponseDTO;
import com.resolve360.model.User;

import java.util.Map;

public interface DashboardService {

    Map<String, Object> getDashboardStats();

    DashboardResponseDTO getDashboardStats(User viewer);

    Map<String, Object> getUserDashboard(Long userId);
}