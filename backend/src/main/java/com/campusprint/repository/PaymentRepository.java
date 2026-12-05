package com.campusprint.repository;

import com.campusprint.model.entity.Payment;
import com.campusprint.model.enums.PaymentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    @EntityGraph(attributePaths = {"order", "student"})
    Optional<Payment> findWithDetailsById(Long id);

    Optional<Payment> findByTransactionRef(String transactionRef);

    Optional<Payment> findTopByOrderIdOrderByCreatedAtDesc(Long orderId);

    boolean existsByOrderIdAndStatus(Long orderId, PaymentStatus status);

    boolean existsByGatewayReferenceIgnoreCaseAndStatusIn(String gatewayReference, Collection<PaymentStatus> statuses);

    @EntityGraph(attributePaths = {"order"})
    List<Payment> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    @EntityGraph(attributePaths = {"order", "student"})
    List<Payment> findAllByOrderByCreatedAtDesc();
}
