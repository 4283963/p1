package com.aquarium.repository;

import com.aquarium.entity.Tank;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TankRepository extends JpaRepository<Tank, Long> {
    Optional<Tank> findByCode(String code);
}
