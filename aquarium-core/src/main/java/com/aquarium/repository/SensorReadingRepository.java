package com.aquarium.repository;

import com.aquarium.entity.SensorReading;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SensorReadingRepository extends JpaRepository<SensorReading, Long> {
    List<SensorReading> findTopNByTankIdOrderByCreatedAtDesc(Long tankId, int limit);
}
