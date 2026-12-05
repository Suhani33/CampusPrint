package com.campusprint.repository;

import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.enums.OrderStatus;
import com.campusprint.model.enums.PaymentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PrintOrderRepository extends JpaRepository<PrintOrder, Long> {

    Optional<PrintOrder> findByOrderCode(String orderCode);

    @EntityGraph(attributePaths = {"student", "printShop", "documents", "documents.requirement"})
    Optional<PrintOrder> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"documents", "documents.requirement"})
    List<PrintOrder> findByStudentIdOrderBySubmittedAtDesc(Long studentId);

    @EntityGraph(attributePaths = {"student", "documents", "documents.requirement"})
    List<PrintOrder> findAllByOrderBySubmittedAtDesc();

    @EntityGraph(attributePaths = {"student"})
    List<PrintOrder> findByStatusInOrderBySubmittedAtAscIdAsc(Collection<OrderStatus> statuses);

    long countByStudentId(Long studentId);

    long countByStudentIdAndStatusIn(Long studentId, Collection<OrderStatus> statuses);

    long countByStatus(OrderStatus status);

    long countByStatusIn(Collection<OrderStatus> statuses);

    long countByPaymentStatus(PaymentStatus paymentStatus);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM PrintOrder o WHERE o.paymentStatus = :status")
    BigDecimal sumTotalAmountByPaymentStatus(@Param("status") PaymentStatus status);

    @Query("""
            SELECT DISTINCT o FROM PrintOrder o
            JOIN FETCH o.student s
            LEFT JOIN FETCH o.documents d
            LEFT JOIN FETCH d.requirement
            WHERE (:keyword IS NULL OR :keyword = ''
                   OR LOWER(o.orderCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(s.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(s.usn) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:department IS NULL OR :department = '' OR LOWER(s.department) = LOWER(:department))
              AND (:status IS NULL OR o.status = :status)
              AND (:paymentStatus IS NULL OR o.paymentStatus = :paymentStatus)
              AND (:fromDate IS NULL OR o.submittedAt >= :fromDate)
              AND (:toDate IS NULL OR o.submittedAt <= :toDate)
            ORDER BY o.submittedAt DESC
            """)
    List<PrintOrder> searchOrders(@Param("keyword") String keyword,
                                  @Param("department") String department,
                                  @Param("status") OrderStatus status,
                                  @Param("paymentStatus") PaymentStatus paymentStatus,
                                  @Param("fromDate") LocalDateTime fromDate,
                                  @Param("toDate") LocalDateTime toDate);
}
