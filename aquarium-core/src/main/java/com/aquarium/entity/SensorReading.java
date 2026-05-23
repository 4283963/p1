package com.aquarium.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "sensor_reading", indexes = {
        @Index(name = "idx_tank_time", columnList = "tankId, createdAt")
})
public class SensorReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long tankId;

    private Double ph;
    private Double temperature;
    private Double nitrite;

    private Boolean abnormal;

    @Column(columnDefinition = "TEXT")
    private String rawPayload;

    private LocalDateTime createdAt = LocalDateTime.now();
}
