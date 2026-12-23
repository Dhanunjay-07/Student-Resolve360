package com.resolve360.service;

import com.resolve360.model.Department;
import com.resolve360.repository.DepartmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepartmentMatchingServiceTest {

    @Mock
    private DepartmentRepository departmentRepository;

    @InjectMocks
    private DepartmentMatchingService matchingService;

    private Department examCell;
    private Department itSupport;

    @BeforeEach
    void setUp() {
        examCell = new Department();
        examCell.setId(10L);
        examCell.setCode("EXAM");
        examCell.setDepartmentName("Examination Cell");
        examCell.setActive(true);

        itSupport = new Department();
        itSupport.setId(20L);
        itSupport.setCode("IT-HELP");
        itSupport.setDepartmentName("IT Support");
        itSupport.setActive(true);
    }

    @Test
    void matchesExactNormalizedAndSynonymDepartmentNames() {
        when(departmentRepository.findByActiveTrue()).thenReturn(List.of(examCell, itSupport));

        // Exact case-insensitive
        DepartmentMatchingService.MatchResult exact = matchingService.matchActiveDepartment("examination cell");
        assertTrue(exact.department().isPresent());
        assertEquals(10L, exact.department().get().getId());

        // Normalized variant ("Examination Department" -> "Examination Cell")
        DepartmentMatchingService.MatchResult variant = matchingService.matchActiveDepartment("Examination Department");
        assertTrue(variant.department().isPresent());
        assertEquals(10L, variant.department().get().getId());

        // Synonym / abbreviation ("Technical Support Desk" -> "IT Support")
        DepartmentMatchingService.MatchResult itMatch = matchingService.matchActiveDepartment("Technical Support Desk");
        assertTrue(itMatch.department().isPresent());
        assertEquals(20L, itMatch.department().get().getId());

        // Department code match
        DepartmentMatchingService.MatchResult codeMatch = matchingService.matchActiveDepartment("EXAM");
        assertTrue(codeMatch.department().isPresent());
        assertEquals(10L, codeMatch.department().get().getId());
    }

    @Test
    void returnsUnassignedWithExplanationWhenNoMatchOrNoActiveDepartments() {
        when(departmentRepository.findByActiveTrue()).thenReturn(List.of(examCell, itSupport));

        DepartmentMatchingService.MatchResult unknown = matchingService.matchActiveDepartment("Campus Transport Office");
        assertTrue(unknown.department().isEmpty());
        assertTrue(unknown.explanation().contains("Campus Transport Office"));
        assertTrue(unknown.explanation().contains("Unassigned"));

        when(departmentRepository.findByActiveTrue()).thenReturn(List.of());
        DepartmentMatchingService.MatchResult empty = matchingService.matchActiveDepartment("Examination Department");
        assertTrue(empty.department().isEmpty());
        assertTrue(empty.explanation().contains("No active departments"));
    }

    @Test
    void doesNotSilentlyPickDepartmentOnAmbiguousTie() {
        Department acadUG = new Department();
        acadUG.setId(30L);
        acadUG.setDepartmentName("Academic Undergraduate");
        acadUG.setActive(true);

        Department acadPG = new Department();
        acadPG.setId(31L);
        acadPG.setDepartmentName("Academic Postgraduate");
        acadPG.setActive(true);

        when(departmentRepository.findByActiveTrue()).thenReturn(List.of(acadUG, acadPG));

        DepartmentMatchingService.MatchResult ambiguous = matchingService.matchActiveDepartment("Academic Affairs");
        assertTrue(ambiguous.department().isEmpty());
        assertTrue(ambiguous.explanation().contains("multiple active departments"));
    }
}
