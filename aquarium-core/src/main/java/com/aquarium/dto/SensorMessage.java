package com.aquarium.dto;

import lombok.Data;

@Data
public class SensorMessage {
    private String tank;
    private Double ph;
    private Double temperature;
    private Double nitrite;
    private Long timestamp;
}
