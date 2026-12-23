package com.resolve360.service;

import com.resolve360.dto.DepartmentInitializationResponseDTO;
import com.resolve360.dto.DepartmentRequestDTO;
import com.resolve360.dto.DepartmentResponseDTO;
import com.resolve360.model.Department;
import com.resolve360.repository.DepartmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class DepartmentServiceImpl implements DepartmentService {

    private record DefaultDepartmentSpec(String code, String departmentName, String description) {
    }

    private static final List<DefaultDepartmentSpec> DEFAULT_DEPARTMENTS = List.of(
            new DefaultDepartmentSpec(
                    "EXAM",
                    "Examination Department",
                    "Handles examination schedules, hall tickets, results, marksheets and examination-related issues."
            ),
            new DefaultDepartmentSpec(
                    "ACAD",
                    "Academic Affairs",
                    "Handles course registration, academic records, timetables and curriculum-related requests."
            ),
            new DefaultDepartmentSpec(
                    "FIN",
                    "Accounts & Finance Department",
                    "Handles tuition fees, payments, refunds, scholarships and financial queries."
            ),
            new DefaultDepartmentSpec(
                    "IT",
                    "IT Support Department",
                    "Handles student portal issues, login problems, technical errors and system access."
            ),
            new DefaultDepartmentSpec(
                    "SW",
                    "Student Welfare Department",
                    "Handles student grievances, welfare, counselling referrals and student assistance."
            ),
            new DefaultDepartmentSpec(
                    "ADMIN",
                    "Administration Department",
                    "Handles student certificates, general administration and official documentation."
            ),
            new DefaultDepartmentSpec(
                    "LIB",
                    "Library Department",
                    "Handles library access, book availability, borrowing and library fines."
            ),
            new DefaultDepartmentSpec(
                    "HOSTEL",
                    "Hostel & Accommodation Department",
                    "Handles hostel allocation, room issues and accommodation requests."
            ),
            new DefaultDepartmentSpec(
                    "PLAC",
                    "Placement & Career Development",
                    "Handles placement registration, recruitment, training and career development."
            ),
            new DefaultDepartmentSpec(
                    "TRANS",
                    "Transportation Department",
                    "Handles bus passes, transport routes and transportation-related issues."
            )
    );

    @Autowired
    private DepartmentRepository departmentRepository;

    @Override
    public Department createDepartment(Department department) {
        return departmentRepository.save(department);
    }

    @Override
    @Transactional
    public DepartmentResponseDTO createDepartmentDto(DepartmentRequestDTO request) {
        String name = request.resolvedName();
        if (!StringUtils.hasText(name)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department name is required");
        }
        String normalizedCode = normalizeCode(request.getCode());
        if (departmentRepository.findByDepartmentNameIgnoreCase(name).isPresent()
                || departmentRepository.existsByDepartmentName(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Department name already exists");
        }
        if (normalizedCode != null && departmentRepository.findByCodeIgnoreCase(normalizedCode).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Department code already exists");
        }

        Department dept = new Department();
        dept.setDepartmentName(name);
        dept.setCode(normalizedCode);
        dept.setDescription(request.getDescription());
        dept.setContactEmail(request.resolvedEmail());
        dept.setContactNumber(request.getContactNumber());
        dept.setLocation(request.getLocation());
        dept.setSlaHours(request.getSlaHours() != null ? request.getSlaHours() : 24);
        dept.setActive(request.getActive() != null ? request.getActive() : Boolean.TRUE);

        return DepartmentResponseDTO.from(departmentRepository.save(dept));
    }

    @Override
    @Transactional
    public synchronized DepartmentInitializationResponseDTO initializeDefaultDepartments() {
        List<DepartmentResponseDTO> created = new ArrayList<>();
        List<DepartmentResponseDTO> existing = new ArrayList<>();

        for (DefaultDepartmentSpec spec : DEFAULT_DEPARTMENTS) {
            Optional<Department> matched = departmentRepository.findByCodeIgnoreCase(spec.code())
                    .or(() -> departmentRepository.findByDepartmentNameIgnoreCase(spec.departmentName()))
                    .or(() -> departmentRepository.findByDepartmentName(spec.departmentName()));

            if (matched.isPresent()) {
                existing.add(DepartmentResponseDTO.from(matched.get()));
                continue;
            }

            Department dept = new Department();
            dept.setCode(spec.code());
            dept.setDepartmentName(spec.departmentName());
            dept.setDescription(spec.description());
            dept.setSlaHours(24);
            dept.setActive(Boolean.TRUE);

            try {
                Department saved = departmentRepository.saveAndFlush(dept);
                created.add(DepartmentResponseDTO.from(saved));
            } catch (DataIntegrityViolationException ex) {
                Department concurrent = departmentRepository.findByCodeIgnoreCase(spec.code())
                        .or(() -> departmentRepository.findByDepartmentNameIgnoreCase(spec.departmentName()))
                        .orElseThrow(() -> ex);
                existing.add(DepartmentResponseDTO.from(concurrent));
            }
        }

        List<DepartmentResponseDTO> allDepartments = getAllDepartmentDtos();
        String message = String.format(
                "Initialized default departments: %d created, %d already existed.",
                created.size(),
                existing.size()
        );

        return new DepartmentInitializationResponseDTO(
                created.size(),
                existing.size(),
                DEFAULT_DEPARTMENTS.size(),
                created,
                existing,
                allDepartments,
                message
        );
    }

    @Override
    public Department getDepartmentById(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
    }

    @Override
    public DepartmentResponseDTO getDepartmentDtoById(Long id) {
        return DepartmentResponseDTO.from(getDepartmentById(id));
    }

    @Override
    public List<Department> getAllDepartments() {
        return departmentRepository.findAll();
    }

    @Override
    public List<DepartmentResponseDTO> getAllDepartmentDtos() {
        return departmentRepository.findAll().stream()
                .map(DepartmentResponseDTO::from)
                .toList();
    }

    @Override
    public Department updateDepartment(Long id, Department department) {
        Department existingDepartment = getDepartmentById(id);

        existingDepartment.setDepartmentName(department.getDepartmentName());
        existingDepartment.setCode(normalizeCode(department.getCode()));
        existingDepartment.setDescription(department.getDescription());
        existingDepartment.setContactEmail(department.getContactEmail());
        existingDepartment.setContactNumber(department.getContactNumber());
        existingDepartment.setLocation(department.getLocation());
        existingDepartment.setSlaHours(department.getSlaHours());
        existingDepartment.setActive(department.getActive());

        return departmentRepository.save(existingDepartment);
    }

    @Override
    @Transactional
    public DepartmentResponseDTO updateDepartmentDto(Long id, DepartmentRequestDTO request) {
        Department existing = getDepartmentById(id);
        String name = request.resolvedName();
        if (StringUtils.hasText(name)) {
            departmentRepository.findByDepartmentNameIgnoreCase(name)
                    .filter(other -> !other.getId().equals(id))
                    .ifPresent(other -> {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Department name already exists");
                    });
            existing.setDepartmentName(name);
        }
        if (request.getCode() != null) {
            String normalizedCode = normalizeCode(request.getCode());
            if (normalizedCode != null) {
                departmentRepository.findByCodeIgnoreCase(normalizedCode)
                        .filter(other -> !other.getId().equals(id))
                        .ifPresent(other -> {
                            throw new ResponseStatusException(HttpStatus.CONFLICT, "Department code already exists");
                        });
            }
            existing.setCode(normalizedCode);
        }
        if (request.getDescription() != null) {
            existing.setDescription(request.getDescription().trim());
        }
        String email = request.resolvedEmail();
        if (email != null) {
            existing.setContactEmail(email);
        }
        if (request.getContactNumber() != null) {
            existing.setContactNumber(request.getContactNumber().trim());
        }
        if (request.getLocation() != null) {
            existing.setLocation(request.getLocation().trim());
        }
        if (request.getSlaHours() != null) {
            existing.setSlaHours(request.getSlaHours());
        }
        if (request.getActive() != null) {
            existing.setActive(request.getActive());
        }
        return DepartmentResponseDTO.from(departmentRepository.save(existing));
    }

    @Override
    public void deleteDepartment(Long id) {
        Department department = getDepartmentById(id);
        departmentRepository.delete(department);
    }

    private static String normalizeCode(String code) {
        if (!StringUtils.hasText(code)) {
            return null;
        }
        return code.trim().toUpperCase();
    }
}
