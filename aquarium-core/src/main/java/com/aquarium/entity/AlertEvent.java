package com.aquarium.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "alert_event", indexes = {
        @Index(name = "idx_alert_tank_time", columnList = "tankId, createdAt")
})
public class AlertEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long tankId;

    @Column(length = 255)
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String detail;

    private Boolean resolved = false;

    private LocalDateTime createdAt = LocalDateTime.now();
}
