package com.campusprint.repository;

import com.campusprint.model.entity.PrintShop;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PrintShopRepository extends JpaRepository<PrintShop, Long> {
    Optional<PrintShop> findByShopCode(String shopCode);
    Optional<PrintShop> findFirstByActiveTrueOrderByIdAsc();
}
