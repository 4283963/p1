package com.aquarium.service;

import com.aquarium.dto.SensorMessage;
import com.aquarium.entity.AlertEvent;
import com.aquarium.entity.SensorReading;
import com.aquarium.entity.Tank;
import com.aquarium.repository.AlertEventRepository;
import com.aquarium.repository.SensorReadingRepository;
import com.aquarium.repository.TankRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class SensorService {

    private static final Logger log = LoggerFactory.getLogger(SensorService.class);

    private final TankRepository tankRepository;
    private final SensorReadingRepository readingRepository;
    private final AlertEventRepository alertRepository;
    private final ObjectMapper objectMapper;
    private final AlertPushService alertPushService;

    @Value("${aquarium.consecutive-alert-count:3}")
    private int consecutiveAlertCount;

    public SensorService(TankRepository tankRepository,
                         SensorReadingRepository readingRepository,
                         AlertEventRepository alertRepository,
                         AlertPushService alertPushService,
                         ObjectMapper objectMapper) {
        this.tankRepository = tankRepository;
        this.readingRepository = readingRepository;
        this.alertRepository = alertRepository;
        this.alertPushService = alertPushService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void handleSensorMessage(String topic, String payload) {
        SensorMessage msg;
        try {
            msg = objectMapper.readValue(payload, SensorMessage.class);
        } catch (Exception e) {
            log.warn("无法解析传感器消息 topic={} payload={}", topic, payload);
            return;
        }
        if (msg.getTank() == null || msg.getTank().isBlank()) {
            log.warn("消息缺少 tank 字段: {}", payload);
            return;
        }

        Tank tank = tankRepository.findByCode(msg.getTank())
                .orElseGet(() -> createTank(msg.getTank()));

        boolean abnormal = isAbnormal(tank, msg);

        SensorReading reading = new SensorReading();
        reading.setTankId(tank.getId());
        reading.setPh(msg.getPh());
        reading.setTemperature(msg.getTemperature());
        reading.setNitrite(msg.getNitrite());
        reading.setAbnormal(abnormal);
        reading.setRawPayload(payload);
        reading.setCreatedAt(msg.getTimestamp() != null
                ? LocalDateTime.now()
                : LocalDateTime.now());
        readingRepository.save(reading);

        tank.setOnline(true);
        tank.setUpdatedAt(LocalDateTime.now());
        tankRepository.save(tank);

        evaluateConsecutiveAbnormal(tank, msg);
    }

    private Tank createTank(String code) {
        Tank tank = new Tank();
        tank.setCode(code);
        tank.setName("鱼缸-" + code);
        return tankRepository.save(tank);
    }

    private boolean isAbnormal(Tank tank, SensorMessage msg) {
        if (msg.getPh() != null && (msg.getPh() < tank.getPhMin() || msg.getPh() > tank.getPhMax())) {
            return true;
        }
        if (msg.getTemperature() != null && (msg.getTemperature() < tank.getTempMin() || msg.getTemperature() > tank.getTempMax())) {
            return true;
        }
        if (msg.getNitrite() != null && msg.getNitrite() > tank.getNitriteMax()) {
            return true;
        }
        return false;
    }

    private void evaluateConsecutiveAbnormal(Tank tank, SensorMessage msg) {
        List<SensorReading> recent = readingRepository.findTopNByTankIdOrderByCreatedAtDesc(tank.getId(), consecutiveAlertCount);
        if (recent.size() < consecutiveAlertCount) {
            return;
        }
        boolean allAbnormal = recent.stream().limit(consecutiveAlertCount).allMatch(r -> Boolean.TRUE.equals(r.getAbnormal()));
        if (allAbnormal && !Boolean.TRUE.equals(tank.getAlerting())) {
            tank.setAlerting(true);
            tankRepository.save(tank);

            List<String> reasons = new ArrayList<>();
            if (msg.getPh() != null) reasons.add(String.format("pH=%.2f", msg.getPh()));
            if (msg.getTemperature() != null) reasons.add(String.format("水温=%.2f℃", msg.getTemperature()));
            if (msg.getNitrite() != null) reasons.add(String.format("亚硝酸盐=%.3f", msg.getNitrite()));

            AlertEvent alert = new AlertEvent();
            alert.setTankId(tank.getId());
            alert.setReason("连续" + consecutiveAlertCount + "次数据异常");
            alert.setDetail(String.join(", ", reasons));
            alert = alertRepository.save(alert);

            alertPushService.pushAlert(tank, alert);
            log.info("触发告警 tank={} id={}", tank.getCode(), alert.getId());
        } else if (!allAbnormal && Boolean.TRUE.equals(tank.getAlerting())) {
            tank.setAlerting(false);
            tankRepository.save(tank);
            log.info("告警解除 tank={}", tank.getCode());
        }
    }
}
