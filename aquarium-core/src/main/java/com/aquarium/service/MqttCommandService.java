package com.aquarium.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.integration.mqtt.support.MqttHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class MqttCommandService {

    private static final Logger log = LoggerFactory.getLogger(MqttCommandService.class);

    private final MessageChannel mqttOutputChannel;
    private final ObjectMapper objectMapper;

    public MqttCommandService(@Qualifier("mqttOutputChannel") MessageChannel mqttOutputChannel,
                              ObjectMapper objectMapper) {
        this.mqttOutputChannel = mqttOutputChannel;
        this.objectMapper = objectMapper;
    }

    public void sendWaterChangedCommand(String tankCode) {
        Map<String, Object> payload = Map.of(
                "action", "WATER_CHANGED",
                "tank", tankCode,
                "intervalSeconds", 60,
                "durationSeconds", 3600,
                "timestamp", System.currentTimeMillis()
        );
        send("aquarium/command/" + tankCode, payload);
    }

    public void sendRestoreCommand(String tankCode) {
        Map<String, Object> payload = Map.of(
                "action", "RESTORE",
                "tank", tankCode,
                "intervalSeconds", 5,
                "timestamp", System.currentTimeMillis()
        );
        send("aquarium/command/" + tankCode, payload);
    }

    private void send(String topic, Object payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            Message<String> message = MessageBuilder
                    .withPayload(json)
                    .setHeader(MqttHeaders.TOPIC, topic)
                    .setHeader(MqttHeaders.QOS, 1)
                    .build();
            mqttOutputChannel.send(message);
            log.info("已发送 MQTT 命令 topic={} payload={}", topic, json);
        } catch (Exception e) {
            log.warn("MQTT 命令发送失败 topic={}", topic, e);
        }
    }
}
