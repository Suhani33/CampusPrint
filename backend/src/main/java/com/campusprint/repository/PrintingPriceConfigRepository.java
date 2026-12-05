package com.campusprint.repository;

import com.campusprint.model.entity.PrintingPriceConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PrintingPriceConfigRepository extends JpaRepository<PrintingPriceConfig, Long> {
    Optional<PrintingPriceConfig> findByPrintShopId(Long printShopId);
}
