package com.campusprint.model.entity;

import com.campusprint.model.enums.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Print shop administrator entity extending AbstractUser.
 */
@Entity
@Table(name = "admins")
public class Admin extends AbstractUser {

    @Column(name = "staff_id", nullable = false, unique = true, length = 40)
    private String staffId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "print_shop_id", nullable = false)
    private PrintShop printShop;

    public Admin() {
    }

    public Admin(String fullName, String email, String passwordHash, String staffId, PrintShop printShop) {
        super(fullName, email, passwordHash);
        this.staffId = staffId;
        this.printShop = printShop;
    }

    @Override
    public UserRole getRole() {
        return UserRole.ROLE_ADMIN;
    }

    @Override
    public String getDashboardPath() {
        return "/admin/dashboard";
    }

    public String getStaffId() {
        return staffId;
    }

    public void setStaffId(String staffId) {
        this.staffId = staffId;
    }

    public PrintShop getPrintShop() {
        return printShop;
    }

    public void setPrintShop(PrintShop printShop) {
        this.printShop = printShop;
    }
}
