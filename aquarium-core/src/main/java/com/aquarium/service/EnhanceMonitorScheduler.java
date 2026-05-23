package com.aquarium.service;

import com.aquarium.entity.Tank;
import com.aquarium.repository.TankRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class EnhanceMonitorScheduler {

    private static final Logger log = LoggerFactory.getLogger(EnhanceMonitorScheduler.class);

    private final TankRepository tankRepository;
    private final MqttCommandService mqttCommandService;

    public EnhanceMonitorScheduler(TankRepository tankRepository,
                                   MqttCommandService mqttCommandService) {
        this.tankRepository = tankRepository;
        this.mqttCommandService = mqttCommandService;
    }

    @Scheduled(fixedRate = 60_000, initialDelay = 10_000)
    public void checkEnhancedMonitoring() {
        LocalDateTime now = LocalDateTime.now();
        List<Tank> expired = tankRepository.findAll().stream()
                .filter(t -> Boolean.TRUE.equals(t.getEnhancedMonitoring())
                        && t.getEnhancedUntil() != null
                        && t.getEnhancedUntil().isBefore(now))
                .toList();
        for (Tank tank : expired) {
            tank.setEnhancedMonitoring(false);
            tank.setEnhancedUntil(null);
            tankRepository.save(tank);
            mqttCommandService.sendRestoreCommand(tank.getCode());
            log.info("鱼缸 {} 强化监控已结束，恢复正常采样频率", tank.getCode());
        }
    }
}
