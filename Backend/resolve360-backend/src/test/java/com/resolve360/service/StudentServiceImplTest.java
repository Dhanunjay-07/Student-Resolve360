package com.resolve360.service;

import com.resolve360.dto.StudentProfileRequestDTO;
import com.resolve360.model.Student;
import com.resolve360.model.User;
import com.resolve360.repository.StudentRepository;
import com.resolve360.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentServiceImplTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private StudentServiceImpl studentService;

    private User studentActor;
    private User adminActor;

    @BeforeEach
    void setUp() {
        studentActor = new User();
        studentActor.setId(5L);
        studentActor.setName("Dhanunjay");
        studentActor.setEmail("kdhanu0607@gmail.com");
        studentActor.setRole(User.Role.STUDENT);

        adminActor = new User();
        adminActor.setId(1L);
        adminActor.setName("System Admin");
        adminActor.setEmail("resolve360.admin@gmail.com");
        adminActor.setRole(User.Role.ADMIN);
    }

    @Test
    void studentCanCreateOwnProfileAndReturnsExistingWithoutDuplicate() {
        StudentProfileRequestDTO req = new StudentProfileRequestDTO(
                "STU-1001", "B.Tech CSE", "Computer Science", 2, null, "A", null
        );
        when(studentRepository.findByUserId(5L)).thenReturn(Optional.empty());
        when(studentRepository.findByStudentId("STU-1001")).thenReturn(Optional.empty());
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> {
            Student s = inv.getArgument(0);
            s.setId(10L);
            return s;
        });

        StudentService.SelfProfileResult first = studentService.createOrReturnMyProfile(req, studentActor);
        assertTrue(first.created());
        assertEquals(10L, first.student().getId());
        assertEquals(5L, first.student().getUser().getId());
        assertEquals("STU-1001", first.student().getStudentId());

        when(studentRepository.findByUserId(5L)).thenReturn(Optional.of(first.student()));
        StudentProfileRequestDTO dupReq = new StudentProfileRequestDTO(
                "STU-9999", "M.Tech AI", "AI", 1, null, "B", null
        );
        StudentService.SelfProfileResult second = studentService.createOrReturnMyProfile(dupReq, studentActor);
        assertFalse(second.created());
        assertEquals(10L, second.student().getId());
        assertEquals("STU-1001", second.student().getStudentId());
        verify(studentRepository).save(any(Student.class));
    }

    @Test
    void studentCannotCreateDirectProfileForAnotherUserOrSubmitInvalidEnrollment() {
        Student target = new Student();
        User otherUser = new User();
        otherUser.setId(99L);
        target.setUser(otherUser);
        target.setStudentId("STU-0099");
        target.setCourse("ECE");

        ResponseStatusException forbidden = assertThrows(
                ResponseStatusException.class,
                () -> studentService.createStudent(target, studentActor)
        );
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
        verify(studentRepository, never()).save(any());

        StudentProfileRequestDTO missingCourse = new StudentProfileRequestDTO(
                "STU-1001", "   ", "CSE", 2, null, "A", null
        );
        ResponseStatusException badReq = assertThrows(
                ResponseStatusException.class,
                () -> studentService.createOrReturnMyProfile(missingCourse, studentActor)
        );
        assertEquals(HttpStatus.BAD_REQUEST, badReq.getStatusCode());

        StudentProfileRequestDTO badYear = new StudentProfileRequestDTO(
                "STU-1001", "CSE", "CSE", 9, null, "A", null
        );
        ResponseStatusException badYearEx = assertThrows(
                ResponseStatusException.class,
                () -> studentService.createOrReturnMyProfile(badYear, studentActor)
        );
        assertEquals(HttpStatus.BAD_REQUEST, badYearEx.getStatusCode());
    }

    @Test
    void adminCanCreateProfileForAnotherStudent() {
        Student target = new Student();
        target.setUser(studentActor);
        target.setStudentId("STU-0005");
        target.setCourse("B.Tech CSE");
        target.setDepartment("Engineering");
        target.setYear(3);
        target.setSection("B");

        when(userRepository.findById(5L)).thenReturn(Optional.of(studentActor));
        when(studentRepository.findByUserId(5L)).thenReturn(Optional.empty());
        when(studentRepository.findByStudentId("STU-0005")).thenReturn(Optional.empty());
        when(studentRepository.save(any(Student.class))).thenAnswer(inv -> {
            Student s = inv.getArgument(0);
            s.setId(1L);
            return s;
        });

        Student created = studentService.createStudent(target, adminActor);
        assertEquals(1L, created.getId());
        assertEquals(5L, created.getUser().getId());
        assertEquals("STU-0005", created.getStudentId());
    }
}
