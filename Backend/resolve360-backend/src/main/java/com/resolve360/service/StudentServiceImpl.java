package com.resolve360.service;

import com.resolve360.dto.StudentProfileRequestDTO;
import com.resolve360.model.Student;
import com.resolve360.model.User;
import com.resolve360.repository.StudentRepository;
import com.resolve360.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class StudentServiceImpl implements StudentService {

    @Autowired
    private StudentRepository studentRepository;

    @Autowired(required = false)
    private UserRepository userRepository;

    @Override
    @Transactional
    public Student createStudent(Student student) {
        return studentRepository.save(student);
    }

    @Override
    @Transactional
    public Student createStudent(Student student, User actor) {
        requireAdmin(actor, "Only administrators can create student profiles directly");
        if (student == null || student.getUser() == null || student.getUser().getId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target user ID is required");
        }
        Long targetUserId = student.getUser().getId();
        User targetUser = userRepository != null
                ? userRepository.findById(targetUserId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target user not found"))
                : student.getUser();
        if (studentRepository.findByUserId(targetUserId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student profile already exists for this user");
        }
        validateEnrollmentFields(student.getStudentId(), student.getCourse(), student.getYear(), null, true);
        student.setUser(targetUser);
        normalizeEnrollmentFields(
                student,
                student.getStudentId(),
                student.getCourse(),
                student.getDepartment(),
                student.getYear(),
                student.getYearOfStudy(),
                student.getSection(),
                student.getLocation()
        );
        return studentRepository.save(student);
    }

    @Override
    public Student getMyProfile(User actor) {
        User authenticated = requireStudentOrAdmin(actor);
        return studentRepository.findByUserId(authenticated.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));
    }

    @Override
    @Transactional
    public SelfProfileResult createOrReturnMyProfile(StudentProfileRequestDTO request, User actor) {
        User authenticated = requireStudentActor(actor);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student profile details are required");
        }

        Student existing = studentRepository.findByUserId(authenticated.getId()).orElse(null);
        if (existing != null) {
            // If an auto-created stub row exists without enrollment details (e.g. course is blank),
            // populate it once from the submitted profile without creating a duplicate row.
            if (!StringUtils.hasText(existing.getCourse())) {
                validateEnrollmentFields(
                        request.getStudentId(),
                        request.getCourse(),
                        request.getYear(),
                        existing.getId(),
                        true
                );
                normalizeEnrollmentFields(
                        existing,
                        request.getStudentId(),
                        request.getCourse(),
                        request.getDepartment(),
                        request.getYear(),
                        request.getYearOfStudy(),
                        request.getSection(),
                        request.getLocation()
                );
                return new SelfProfileResult(studentRepository.save(existing), false);
            }
            return new SelfProfileResult(existing, false);
        }

        validateEnrollmentFields(request.getStudentId(), request.getCourse(), request.getYear(), null, true);

        Student created = new Student();
        created.setUser(authenticated);
        normalizeEnrollmentFields(
                created,
                request.getStudentId(),
                request.getCourse(),
                request.getDepartment(),
                request.getYear(),
                request.getYearOfStudy(),
                request.getSection(),
                request.getLocation()
        );
        return new SelfProfileResult(studentRepository.save(created), true);
    }

    @Override
    @Transactional
    public Student updateMyProfile(StudentProfileRequestDTO request, User actor) {
        User authenticated = requireStudentActor(actor);
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student profile details are required");
        }

        Student existing = studentRepository.findByUserId(authenticated.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student profile not found"));

        String nextStudentId = request.getStudentId() != null ? request.getStudentId() : existing.getStudentId();
        String nextCourse = request.getCourse() != null ? request.getCourse() : existing.getCourse();
        Integer nextYear = request.getYear() != null ? request.getYear() : existing.getYear();
        validateEnrollmentFields(nextStudentId, nextCourse, nextYear, existing.getId(), true);

        normalizeEnrollmentFields(
                existing,
                request.getStudentId(),
                request.getCourse(),
                request.getDepartment(),
                request.getYear(),
                request.getYearOfStudy(),
                request.getSection(),
                request.getLocation()
        );
        return studentRepository.save(existing);
    }

    @Override
    public Student getStudentById(Long id) {
        return findStudentOrNotFound(id);
    }

    @Override
    public Student getStudentById(Long id, User viewer) {
        Student student = findStudentOrNotFound(id);
        assertCanAccessStudent(student, viewer);
        return student;
    }

    @Override
    public List<Student> getAllStudents() {
        return studentRepository.findAll();
    }

    @Override
    public List<Student> getVisibleStudents(User viewer) {
        if (viewer == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (viewer.getRole() == User.Role.ADMIN) {
            return studentRepository.findAll();
        }
        if (viewer.getRole() == User.Role.STUDENT) {
            return studentRepository.findByUserId(viewer.getId())
                    .map(List::of)
                    .orElseGet(List::of);
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to student directory");
    }

    @Override
    @Transactional
    public Student updateStudent(Long id, Student student) {
        Student existingStudent = findStudentOrNotFound(id);

        if (student.getUser() != null) {
            existingStudent.setUser(student.getUser());
        }
        if (student.getStudentId() != null) {
            existingStudent.setStudentId(student.getStudentId());
        }
        if (student.getCourse() != null) {
            existingStudent.setCourse(student.getCourse());
        }
        if (student.getDepartment() != null) {
            existingStudent.setDepartment(student.getDepartment());
        }
        if (student.getYear() != null) {
            existingStudent.setYear(student.getYear());
        }
        if (student.getYearOfStudy() != null) {
            existingStudent.setYearOfStudy(student.getYearOfStudy());
        }
        if (student.getSection() != null) {
            existingStudent.setSection(student.getSection());
        }
        if (student.getLocation() != null) {
            existingStudent.setLocation(student.getLocation());
        }

        return studentRepository.save(existingStudent);
    }

    @Override
    @Transactional
    public Student updateStudent(Long id, Student updates, User actor) {
        Student existing = findStudentOrNotFound(id);
        assertCanAccessStudent(existing, actor);

        if (actor.getRole() == User.Role.ADMIN && StringUtils.hasText(updates.getStudentId())) {
            existing.setStudentId(updates.getStudentId().trim());
        }
        if (updates.getCourse() != null) {
            existing.setCourse(updates.getCourse().trim());
        }
        if (updates.getDepartment() != null) {
            existing.setDepartment(updates.getDepartment().trim());
        }
        if (updates.getYear() != null) {
            existing.setYear(updates.getYear());
        }
        if (updates.getYearOfStudy() != null) {
            existing.setYearOfStudy(updates.getYearOfStudy().trim());
        }
        if (updates.getSection() != null) {
            existing.setSection(updates.getSection().trim());
        }
        if (updates.getLocation() != null) {
            existing.setLocation(updates.getLocation().trim());
        }

        return studentRepository.save(existing);
    }

    @Override
    @Transactional
    public void deleteStudent(Long id) {
        Student student = findStudentOrNotFound(id);
        studentRepository.delete(student);
    }
    @Override
    @Transactional
    public void deleteStudent(Long id, User actor) {
        requireAdmin(actor, "Only administrators can delete student profiles");
        Student student = findStudentOrNotFound(id);
        studentRepository.delete(student);
    }

    private Student findStudentOrNotFound(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));
    }

    private void requireAdmin(User actor, String message) {
        if (actor == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (actor.getRole() != User.Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }
    }

    private void assertCanAccessStudent(Student student, User viewer) {
        if (viewer == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (viewer.getRole() == User.Role.ADMIN) {
            return;
        }
        if (viewer.getRole() == User.Role.STUDENT) {
            Long ownerUserId = student.getUser() != null ? student.getUser().getId() : null;
            if (!viewer.getId().equals(ownerUserId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You do not have permission to access another student's profile"
                );
            }
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to student profile");
    }

    private User requireStudentActor(User actor) {
        if (actor == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (actor.getRole() != User.Role.STUDENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only authenticated students can manage their own student profile"
            );
        }
        return actor;
    }

    private User requireStudentOrAdmin(User actor) {
        if (actor == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        if (actor.getRole() != User.Role.STUDENT && actor.getRole() != User.Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to student profile");
        }
        return actor;
    }

    private void validateEnrollmentFields(
            String studentId,
            String course,
            Integer year,
            Long currentProfileId,
            boolean requireMandatory
    ) {
        if (requireMandatory) {
            if (!StringUtils.hasText(studentId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student ID is required");
            }
            if (!StringUtils.hasText(course)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Course is required");
            }
        }
        if (year != null && (year < 1 || year > 6)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Year must be between 1 and 6");
        }
        if (StringUtils.hasText(studentId)) {
            String trimmedId = studentId.trim();
            studentRepository.findByStudentId(trimmedId).ifPresent(other -> {
                if (currentProfileId == null || !currentProfileId.equals(other.getId())) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Student ID is already assigned to another student"
                    );
                }
            });
        }
    }

    private void normalizeEnrollmentFields(
            Student target,
            String studentId,
            String course,
            String department,
            Integer year,
            String yearOfStudy,
            String section,
            String location
    ) {
        if (StringUtils.hasText(studentId)) {
            target.setStudentId(studentId.trim());
        }
        if (course != null) {
            target.setCourse(course.trim());
        }
        if (department != null) {
            target.setDepartment(department.trim());
        }
        if (year != null) {
            target.setYear(year);
            if (!StringUtils.hasText(yearOfStudy)) {
                target.setYearOfStudy("Year " + year);
            }
        }
        if (yearOfStudy != null) {
            target.setYearOfStudy(yearOfStudy.trim());
        }
        if (section != null) {
            target.setSection(section.trim());
        }
        if (location != null) {
            target.setLocation(location.trim());
        }
    }
}
