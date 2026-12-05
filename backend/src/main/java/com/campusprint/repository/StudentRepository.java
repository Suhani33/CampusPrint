package com.campusprint.repository;

import com.campusprint.model.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    Optional<Student> findByEmailIgnoreCase(String email);
    Optional<Student> findByUsnIgnoreCase(String usn);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUsnIgnoreCase(String usn);
}
