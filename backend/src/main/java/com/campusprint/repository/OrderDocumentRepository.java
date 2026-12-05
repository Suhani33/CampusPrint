package com.campusprint.repository;

import com.campusprint.model.entity.OrderDocument;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderDocumentRepository extends JpaRepository<OrderDocument, Long> {
    @EntityGraph(attributePaths = {"order", "order.student"})
    Optional<OrderDocument> findWithOrderById(Long id);
}
