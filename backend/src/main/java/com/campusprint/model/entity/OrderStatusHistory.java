package com.campusprint.model.entity;

import com.campusprint.model.enums.OrderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "order_status_history")
public class OrderStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private PrintOrder order;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40, columnDefinition = "VARCHAR(40)")
    private OrderStatus status;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @Column(name = "changed_by_role", nullable = false, length = 32)
    private String changedByRole;

    @Column(name = "changed_by_email", nullable = false, length = 150)
    private String changedByEmail;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt = LocalDateTime.now();

    public OrderStatusHistory() {
    }

    public OrderStatusHistory(PrintOrder order, OrderStatus status, String remarks, String changedByRole, String changedByEmail) {
        this.order = order;
        this.status = status;
        this.remarks = remarks;
        this.changedByRole = changedByRole;
        this.changedByEmail = changedByEmail;
        this.changedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public PrintOrder getOrder() {
        return order;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getRemarks() {
        return remarks;
    }

    public String getChangedByRole() {
        return changedByRole;
    }

    public String getChangedByEmail() {
        return changedByEmail;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }
}
