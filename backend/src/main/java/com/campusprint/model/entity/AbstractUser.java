package com.campusprint.model.entity;

import com.campusprint.model.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

/**
 * Abstract base user class shared by Student and Admin (Inheritance + Abstraction + Polymorphism).
 */
@MappedSuperclass
public abstract class AbstractUser extends BaseEntity {

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "email", nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected AbstractUser() {
    }

    protected AbstractUser(String fullName, String email, String passwordHash) {
        this.fullName = fullName;
        this.email = email == null ? null : email.trim().toLowerCase();
        this.passwordHash = passwordHash;
        this.active = true;
    }

    public abstract UserRole getRole();

    public abstract String getDashboardPath();

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email == null ? null : email.trim().toLowerCase();
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
