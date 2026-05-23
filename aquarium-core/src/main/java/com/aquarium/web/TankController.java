package com.aquarium.web;

import com.aquarium.entity.AlertEvent;
import com.aquarium.entity.SensorReading;
import com.aquarium.entity.Tank;
import com.aquarium.repository.AlertEventRepository;
import com.aquarium.repository.SensorReadingRepository;
import com.aquarium.repository.TankRepository;
import com.aquarium.service.AlertPushService;
import com.aquarium.service.MqttCommandService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class TankController {

    private final TankRepository tankRepository;
    private final SensorReadingRepository readingRepository;
    private final AlertEventRepository alertEventRepository;
    private final AlertPushService alertPushService;
    private final MqttCommandService mqttCommandService;

    public TankController(TankRepository tankRepository,
                          SensorReadingRepository readingRepository,
                          AlertEventRepository alertEventRepository,
                          AlertPushService alertPushService,
                          MqttCommandService mqttCommandService) {
        this.tankRepository = tankRepository;
        this.readingRepository = readingRepository;
        this.alertEventRepository = alertEventRepository;
        this.alertPushService = alertPushService;
        this.mqttCommandService = mqttCommandService;
    }

    @GetMapping("/tanks")
    public List<Map<String, Object>> listTanks() {
        return tankRepository.findAll().stream().map(this::toTankView).toList();
    }

    @GetMapping("/tanks/{id}")
    public Map<String, Object> tankDetail(@PathVariable Long id) {
        Tank tank = tankRepository.findById(id).orElseThrow();
        return toTankView(tank);
    }

    @PutMapping("/tanks/{id}")
    public Tank updateTank(@PathVariable Long id, @RequestBody Tank patch) {
        Tank tank = tankRepository.findById(id).orElseThrow();
        if (patch.getName() != null) tank.setName(patch.getName());
        if (patch.getPhMin() != null) tank.setPhMin(patch.getPhMin());
        if (patch.getPhMax() != null) tank.setPhMax(patch.getPhMax());
        if (patch.getTempMin() != null) tank.setTempMin(patch.getTempMin());
        if (patch.getTempMax() != null) tank.setTempMax(patch.getTempMax());
        if (patch.getNitriteMax() != null) tank.setNitriteMax(patch.getNitriteMax());
        return tankRepository.save(tank);
    }

    @PostMapping("/tanks/{id}/water-changed")
    public Map<String, Object> waterChanged(@PathVariable Long id) {
        Tank tank = tankRepository.findById(id).orElseThrow();
        LocalDateTime now = LocalDateTime.now();
        tank.setWaterChangedAt(now);
        tank.setEnhancedMonitoring(true);
        tank.setEnhancedUntil(now.plusHours(1));
        tank.setAlerting(false);
        tankRepository.save(tank);

        mqttCommandService.sendWaterChangedCommand(tank.getCode());

        Map<String, Object> resp = new HashMap<>();
        resp.put("ok", true);
        resp.put("tankId", tank.getId());
        resp.put("tankCode", tank.getCode());
        resp.put("enhancedUntil", tank.getEnhancedUntil());
        return resp;
    }

    @GetMapping("/tanks/{id}/readings")
    public List<SensorReading> readings(@PathVariable Long id,
                                        @RequestParam(defaultValue = "50") int limit) {
        return readingRepository.findTopNByTankIdOrderByCreatedAtDesc(id, limit);
    }

    @GetMapping("/alerts")
    public List<AlertEvent> alerts() {
        return alertEventRepository.findByResolvedFalseOrderByCreatedAtDesc();
    }

    @PostMapping("/alerts/{id}/resolve")
    public AlertEvent resolve(@PathVariable Long id) {
        AlertEvent alert = alertEventRepository.findById(id).orElseThrow();
        alert.setResolved(true);
        return alertEventRepository.save(alert);
    }

    @GetMapping(path = "/stream/alerts", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamAlerts(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-cache");
        String clientId = "client-" + System.currentTimeMillis() + "-" + Math.random();
        return alertPushService.subscribe(clientId);
    }

    private Map<String, Object> toTankView(Tank tank) {
        Map<String, Object> view = new HashMap<>();
        view.put("id", tank.getId());
        view.put("code", tank.getCode());
        view.put("name", tank.getName());
        view.put("online", tank.getOnline());
        view.put("alerting", tank.getAlerting());
        view.put("enhancedMonitoring", tank.getEnhancedMonitoring());
        view.put("waterChangedAt", tank.getWaterChangedAt());
        view.put("enhancedUntil", tank.getEnhancedUntil());
        view.put("updatedAt", tank.getUpdatedAt());
        view.put("thresholds", Map.of(
                "phMin", tank.getPhMin(),
                "phMax", tank.getPhMax(),
                "tempMin", tank.getTempMin(),
                "tempMax", tank.getTempMax(),
                "nitriteMax", tank.getNitriteMax()
        ));
        List<SensorReading> latest = readingRepository.findTopNByTankIdOrderByCreatedAtDesc(tank.getId(), 1);
        if (!latest.isEmpty()) {
            SensorReading r = latest.get(0);
            view.put("latest", Map.of(
                    "ph", r.getPh(),
                    "temperature", r.getTemperature(),
                    "nitrite", r.getNitrite(),
                    "abnormal", r.getAbnormal(),
                    "createdAt", r.getCreatedAt()
            ));
        } else {
            view.put("latest", null);
        }
        return view;
    }
}
