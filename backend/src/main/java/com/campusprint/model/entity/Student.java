package com.campusprint.model.entity;

import com.campusprint.model.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Student domain entity extending AbstractUser.
 */
@Entity
@Table(name = "students")
public class Student extends AbstractUser {

    @Column(name = "usn", nullable = false, unique = true, length = 40)
    private String usn;

    @Column(name = "department", nullable = false, length = 80)
    private String department;

    @Column(name = "semester", nullable = false)
    private Integer semester;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    public Student() {
    }

    public Student(String fullName, String email, String passwordHash, String usn, String department, Integer semester) {
        super(fullName, email, passwordHash);
        this.usn = usn == null ? null : usn.trim().toUpperCase();
        this.department = department;
        this.semester = semester;
        this.emailVerified = true;
    }

    @Override
    public UserRole getRole() {
        return UserRole.ROLE_STUDENT;
    }

    @Override
    public String getDashboardPath() {
        return "/student/dashboard";
    }

    public String getUsn() {
        return usn;
    }

    public void setUsn(String usn) {
        this.usn = usn == null ? null : usn.trim().toUpperCase();
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public Integer getSemester() {
        return semester;
    }

    public void setSemester(Integer semester) {
        this.semester = semester;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }
}
