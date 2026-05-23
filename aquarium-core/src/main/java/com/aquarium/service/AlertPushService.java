package com.aquarium.service;

import com.aquarium.entity.AlertEvent;
import com.aquarium.entity.Tank;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AlertPushService {

    private static final Logger log = LoggerFactory.getLogger(AlertPushService.class);

    private final ConcurrentHashMap<String, SseEmitter> emitters = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public SseEmitter subscribe(String clientId) {
        SseEmitter emitter = new SseEmitter(0L);
        emitter.onCompletion(() -> emitters.remove(clientId));
        emitter.onTimeout(() -> emitters.remove(clientId));
        emitter.onError(t -> emitters.remove(clientId));
        emitters.put(clientId, emitter);
        try {
            emitter.send(SseEmitter.event().name("connected").data("{\"ok\":true}"));
        } catch (IOException e) {
            log.warn("SSE 连接确认发送失败", e);
        }
        return emitter;
    }

    public void pushAlert(Tank tank, AlertEvent alert) {
        Map<String, Object> data = Map.of(
                "tankId", tank.getId(),
                "tankCode", tank.getCode() == null ? "" : tank.getCode(),
                "tankName", tank.getName() == null ? "" : tank.getName(),
                "alertId", alert.getId(),
                "reason", alert.getReason() == null ? "" : alert.getReason(),
                "detail", alert.getDetail() == null ? "" : alert.getDetail(),
                "createdAt", alert.getCreatedAt().toString()
        );
        String json;
        try {
            json = objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            log.warn("告警序列化失败", e);
            return;
        }
        for (Map.Entry<String, SseEmitter> entry : emitters.entrySet()) {
            try {
                entry.getValue().send(SseEmitter.event().name("alert").data(json));
            } catch (IOException e) {
                log.warn("SSE 推送失败 client={}", entry.getKey());
                entry.getValue().complete();
                emitters.remove(entry.getKey());
            }
        }
    }
}
