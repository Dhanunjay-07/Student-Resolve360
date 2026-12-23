package com.resolve360.service;

import com.resolve360.model.Department;
import com.resolve360.model.Staff;
import com.resolve360.model.User;
import com.resolve360.repository.DepartmentRepository;
import com.resolve360.repository.StaffRepository;
import com.resolve360.repository.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class StaffServiceImpl implements StaffService {

    @Autowired
    private StaffRepository staffRepository;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Autowired(required = false)
    private DepartmentRepository departmentRepository;

    @Autowired(required = false)
    private RoutingService routingService;

    @Override
    @Transactional
    public Staff createStaff(Staff staff) {
        if (staff == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Staff payload is required");
        }
        if (!StringUtils.hasText(staff.getEmployeeId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Employee ID is required");
        }
        String employeeId = staff.getEmployeeId().trim();
        if (staffRepository.findByEmployeeId(employeeId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee ID already exists");
        }
        staff.setEmployeeId(employeeId);

        if (staff.getUser() == null || staff.getUser().getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User is required");
        }
        Long userId = staff.getUser().getId();
        if (staffRepository.findByUserId(userId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Staff profile already exists for this user");
        }
        if (userRepository != null) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
            staff.setUser(user);
        }

        if (staff.getDepartment() != null && staff.getDepartment().getId() != null && departmentRepository != null) {
            Department department = departmentRepository.findById(staff.getDepartment().getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
            staff.setDepartment(department);
        }
        if (staff.getAvailable() == null) {
            staff.setAvailable(true);
        }
        Staff saved = staffRepository.saveAndFlush(staff);
        retryDepartmentAutoAssignment(saved);
        return saved;
    }

    @Override
    public Staff getStaffById(Long id) {
        return staffRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Staff not found"));
    }

    @Override
    public List<Staff> getAllStaff() {
        return staffRepository.findAll();
    }

    @Override
    @Transactional
    public Staff updateStaff(Long id, Staff staff) {
        Staff existingStaff = getStaffById(id);

        if (staff.getUser() != null && staff.getUser().getId() != null) {
            Long requestedUserId = staff.getUser().getId();
            staffRepository.findByUserId(requestedUserId)
                    .filter(other -> !other.getId().equals(id))
                    .ifPresent(other -> {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Staff profile already exists for this user");
                    });
            if (userRepository != null) {
                User user = userRepository.findById(requestedUserId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
                existingStaff.setUser(user);
            } else {
                existingStaff.setUser(staff.getUser());
            }
        }

        if (staff.getDepartment() != null && staff.getDepartment().getId() != null) {
            if (departmentRepository != null) {
                Department department = departmentRepository.findById(staff.getDepartment().getId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
                existingStaff.setDepartment(department);
            } else {
                existingStaff.setDepartment(staff.getDepartment());
            }
        }

        if (StringUtils.hasText(staff.getEmployeeId())) {
            String employeeId = staff.getEmployeeId().trim();
            staffRepository.findByEmployeeId(employeeId)
                    .filter(other -> !other.getId().equals(id))
                    .ifPresent(other -> {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Employee ID already exists");
                    });
            existingStaff.setEmployeeId(employeeId);
        }
        if (staff.getDesignation() != null) {
            existingStaff.setDesignation(staff.getDesignation().trim());
        }
        if (staff.getOffice() != null) {
            existingStaff.setOffice(staff.getOffice().trim());
        }
        if (staff.getAvailable() != null) {
            existingStaff.setAvailable(staff.getAvailable());
        }

        Staff saved = staffRepository.saveAndFlush(existingStaff);
        retryDepartmentAutoAssignment(saved);
        return saved;
    }

    private void retryDepartmentAutoAssignment(Staff staff) {
        if (routingService == null || staff == null || staff.getDepartment() == null) {
            return;
        }
        if (Boolean.TRUE.equals(staff.getAvailable())
                && (staff.getUser() == null || !Boolean.FALSE.equals(staff.getUser().getActive()))) {
            routingService.assignUnassignedRequestsForDepartment(staff.getDepartment().getId());
        }
    }

    @Override
    @Transactional
    public void deleteStaff(Long id) {
        Staff staff = getStaffById(id);
        staffRepository.delete(staff);
    }
}