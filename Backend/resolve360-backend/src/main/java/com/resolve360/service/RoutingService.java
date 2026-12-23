package com.resolve360.service;

import com.resolve360.dto.SupportRequestResponseDTO;
import com.resolve360.model.Staff;
import com.resolve360.model.SupportRequest;
import com.resolve360.model.User;

import java.util.Optional;

public interface RoutingService {

    SupportRequest assignDepartment(Long requestId, Long departmentId);

    SupportRequest assignStaff(Long requestId, Long staffId);

    SupportRequest autoAssign(Long requestId);

    Optional<Staff> findFirstAvailableStaff(Long departmentId);

    Optional<Staff> findLeastLoadedAvailableStaff(Long departmentId);

    Optional<Staff> reserveLeastLoadedAvailableStaffForRequest(Long departmentId);

    int assignUnassignedRequestsForDepartment(Long departmentId);

    SupportRequestResponseDTO assignDepartmentAndStaff(
            Long requestId,
            Long departmentId,
            Long staffId,
            User actor
    );
}
