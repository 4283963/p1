package com.aquarium.repository;

import com.aquarium.entity.AlertEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AlertEventRepository extends JpaRepository<AlertEvent, Long> {
    List<AlertEvent> findByResolvedFalseOrderByCreatedAtDesc();
}
