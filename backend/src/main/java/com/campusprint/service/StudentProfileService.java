package com.campusprint.service;

import com.campusprint.exception.CampusPrintException;
import com.campusprint.exception.ResourceNotFoundException;
import com.campusprint.model.entity.Student;
import com.campusprint.repository.StudentRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentProfileService {

    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;

    public StudentProfileService(StudentRepository studentRepository, PasswordEncoder passwordEncoder) {
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Student getById(Long studentId) {
        return studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found."));
    }

    @Transactional
    public void updateProfile(Long studentId, String fullName, String department, Integer semester) {
        Student student = getById(studentId);
        if (fullName == null || fullName.isBlank()) {
            throw new CampusPrintException("Full name cannot be blank.");
        }
        if (department == null || department.isBlank()) {
            throw new CampusPrintException("Department cannot be blank.");
        }
        if (semester == null || semester < 1 || semester > 10) {
            throw new CampusPrintException("Semester must be between 1 and 10.");
        }
        student.setFullName(fullName.trim());
        student.setDepartment(department.trim());
        student.setSemester(semester);
        studentRepository.save(student);
    }

    @Transactional
    public void changePassword(Long studentId, String currentPassword, String newPassword, String confirmPassword) {
        Student student = getById(studentId);
        if (!passwordEncoder.matches(currentPassword, student.getPasswordHash())) {
            throw new CampusPrintException("Current password is incorrect.");
        }
        if (newPassword == null || newPassword.length() < 8) {
            throw new CampusPrintException("New password must be at least 8 characters.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new CampusPrintException("New password and confirmation do not match.");
        }
        student.setPasswordHash(passwordEncoder.encode(newPassword));
        studentRepository.save(student);
    }
}
