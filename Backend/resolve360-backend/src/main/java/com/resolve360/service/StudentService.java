package com.resolve360.service;

import com.resolve360.dto.StudentProfileRequestDTO;
import com.resolve360.model.Student;
import com.resolve360.model.User;

import java.util.List;

public interface StudentService {

    record SelfProfileResult(Student student, boolean created) {
    }

    Student createStudent(Student student);

    Student createStudent(Student student, User actor);

    Student getMyProfile(User actor);

    SelfProfileResult createOrReturnMyProfile(StudentProfileRequestDTO request, User actor);

    Student updateMyProfile(StudentProfileRequestDTO request, User actor);

    Student getStudentById(Long id);

    Student getStudentById(Long id, User viewer);

    List<Student> getAllStudents();

    List<Student> getVisibleStudents(User viewer);

    Student updateStudent(Long id, Student student);

    Student updateStudent(Long id, Student student, User actor);

    void deleteStudent(Long id);

    void deleteStudent(Long id, User actor);
}
