package com.aquarium.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "tank")
public class Tank {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 64)
    private String code;

    @Column(length = 128)
    private String name;

    private Double phMin = 6.0;
    private Double phMax = 8.5;
    private Double tempMin = 20.0;
    private Double tempMax = 30.0;
    private Double nitriteMax = 0.5;

    private Boolean online = false;
    private Boolean alerting = false;

    private LocalDateTime waterChangedAt;
    private LocalDateTime enhancedUntil;
    private Boolean enhancedMonitoring = false;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();
}
