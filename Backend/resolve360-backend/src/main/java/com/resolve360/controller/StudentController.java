package com.resolve360.controller;

import com.resolve360.dto.StudentProfileRequestDTO;
import com.resolve360.dto.StudentResponseDTO;
import com.resolve360.model.Student;
import com.resolve360.model.User;
import com.resolve360.security.CurrentUserService;
import com.resolve360.service.StudentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentService studentService;
    private final CurrentUserService currentUserService;

    public StudentController(
            StudentService studentService,
            CurrentUserService currentUserService
    ) {
        this.studentService = studentService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/me/profile")
    public ResponseEntity<StudentResponseDTO> getMyProfile(Authentication authentication) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(StudentResponseDTO.from(studentService.getMyProfile(actor)));
    }

    @PostMapping("/me/profile")
    public ResponseEntity<StudentResponseDTO> createMyProfile(
            Authentication authentication,
            @RequestBody StudentProfileRequestDTO request
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        StudentService.SelfProfileResult result = studentService.createOrReturnMyProfile(request, actor);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(StudentResponseDTO.from(result.student()));
    }

    @PutMapping("/me/profile")
    public ResponseEntity<StudentResponseDTO> updateMyProfile(
            Authentication authentication,
            @RequestBody StudentProfileRequestDTO request
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(StudentResponseDTO.from(studentService.updateMyProfile(request, actor)));
    }

    @PostMapping
    public ResponseEntity<StudentResponseDTO> createStudent(
            Authentication authentication,
            @RequestBody Student student
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(StudentResponseDTO.from(studentService.createStudent(student, actor)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<StudentResponseDTO> getStudentById(
            Authentication authentication,
            @PathVariable Long id
    ) {
        User viewer = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(StudentResponseDTO.from(studentService.getStudentById(id, viewer)));
    }

    @GetMapping
    public ResponseEntity<List<StudentResponseDTO>> getAllStudents(Authentication authentication) {
        User viewer = currentUserService.requireCurrentUser(authentication);
        List<StudentResponseDTO> students = studentService.getVisibleStudents(viewer).stream()
                .map(StudentResponseDTO::from)
                .toList();
        return ResponseEntity.ok(students);
    }

    @PutMapping("/{id}")
    public ResponseEntity<StudentResponseDTO> updateStudent(
            Authentication authentication,
            @PathVariable Long id,
            @RequestBody Student student
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        return ResponseEntity.ok(StudentResponseDTO.from(studentService.updateStudent(id, student, actor)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStudent(
            Authentication authentication,
            @PathVariable Long id
    ) {
        User actor = currentUserService.requireCurrentUser(authentication);
        studentService.deleteStudent(id, actor);
        return ResponseEntity.noContent().build();
    }
}
