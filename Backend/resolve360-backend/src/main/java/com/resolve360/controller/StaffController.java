package com.resolve360.controller;

import com.resolve360.dto.StaffResponseDTO;
import com.resolve360.model.Staff;
import com.resolve360.model.SupportRequest;
import com.resolve360.repository.SupportRequestRepository;
import com.resolve360.service.StaffService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/staff")
public class StaffController {

    private final StaffService staffService;

    @Autowired(required = false)
    private SupportRequestRepository supportRequestRepository;

    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    @PostMapping
    public ResponseEntity<Staff> createStaff(@RequestBody Staff staff) {
        return ResponseEntity.status(HttpStatus.CREATED).body(staffService.createStaff(staff));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Staff> getStaffById(@PathVariable Long id) {
        return ResponseEntity.ok(staffService.getStaffById(id));
    }

    @GetMapping
    public ResponseEntity<List<Staff>> getAllStaff() {
        return ResponseEntity.ok(staffService.getAllStaff());
    }

    @GetMapping("/directory")
    public ResponseEntity<List<StaffResponseDTO>> getStaffDirectory() {
        Map<Long, Long> workloadMap = supportRequestRepository == null
                ? Collections.emptyMap()
                : supportRequestRepository.countActiveWorkloadByStaff(
                                List.of(SupportRequest.Status.RESOLVED, SupportRequest.Status.CLOSED))
                        .stream()
                        .collect(Collectors.toMap(
                                SupportRequestRepository.StaffWorkloadProjection::getStaffId,
                                SupportRequestRepository.StaffWorkloadProjection::getActiveCount,
                                Long::sum
                        ));

        List<StaffResponseDTO> directory = staffService.getAllStaff().stream()
                .map(staff -> new StaffResponseDTO(
                        staff.getId(),
                        staff.getUser() != null ? staff.getUser().getId() : null,
                        staff.getUser() != null ? staff.getUser().getName() : null,
                        staff.getUser() != null ? staff.getUser().getEmail() : null,
                        staff.getUser() != null ? staff.getUser().getPhone() : null,
                        staff.getDepartment() != null ? staff.getDepartment().getId() : null,
                        staff.getDepartment() != null ? staff.getDepartment().getDepartmentName() : null,
                        staff.getEmployeeId(),
                        staff.getDesignation(),
                        staff.getAvailable(),
                        staff.getUser() == null || !Boolean.FALSE.equals(staff.getUser().getActive()),
                        workloadMap.getOrDefault(staff.getId(), 0L)
                ))
                .toList();
        return ResponseEntity.ok(directory);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Staff> updateStaff(
            @PathVariable Long id,
            @RequestBody Staff staff
    ) {
        return ResponseEntity.ok(staffService.updateStaff(id, staff));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStaff(@PathVariable Long id) {
        staffService.deleteStaff(id);
        return ResponseEntity.noContent().build();
    }
}
