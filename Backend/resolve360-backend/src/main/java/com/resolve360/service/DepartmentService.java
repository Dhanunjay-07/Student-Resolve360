package com.resolve360.service;

import com.resolve360.dto.DepartmentInitializationResponseDTO;
import com.resolve360.dto.DepartmentRequestDTO;
import com.resolve360.dto.DepartmentResponseDTO;
import com.resolve360.model.Department;

import java.util.List;

public interface DepartmentService {

    Department createDepartment(Department department);

    DepartmentResponseDTO createDepartmentDto(DepartmentRequestDTO request);

    DepartmentInitializationResponseDTO initializeDefaultDepartments();

    Department getDepartmentById(Long id);

    DepartmentResponseDTO getDepartmentDtoById(Long id);

    List<Department> getAllDepartments();

    List<DepartmentResponseDTO> getAllDepartmentDtos();

    Department updateDepartment(Long id, Department department);

    DepartmentResponseDTO updateDepartmentDto(Long id, DepartmentRequestDTO request);

    void deleteDepartment(Long id);
}
