package com.resolve360.repository;

import com.resolve360.model.Staff;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffRepository extends JpaRepository<Staff, Long> {

    Optional<Staff> findByEmployeeId(String employeeId);

    Optional<Staff> findByUserId(Long userId);

    List<Staff> findByDepartmentId(Long departmentId);

    List<Staff> findByAvailableTrue();

    List<Staff> findByDepartmentIdAndAvailableTrue(Long departmentId);

    boolean existsByEmployeeId(String employeeId);
}