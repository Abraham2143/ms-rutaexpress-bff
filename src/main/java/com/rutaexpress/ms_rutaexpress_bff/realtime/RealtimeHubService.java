package com.rutaexpress.ms_rutaexpress_bff.realtime;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArrayList;

import com.rutaexpress.ms_rutaexpress_bff.dto.RealtimeEventDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
@EnableScheduling
public class RealtimeHubService {

    private static final Logger log = LoggerFactory.getLogger(RealtimeHubService.class);
    private static final int MAX_RECENT_EVENTS = 30;
    private static final long SSE_TIMEOUT_MS = 25_000L;

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final Deque<RealtimeEventDto> recentNotifications = new ConcurrentLinkedDeque<>();

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emitters.add(emitter);

        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> {
            emitters.remove(emitter);
            try {
                emitter.complete();
            } catch (Exception ignored) {
            }
        });
        emitter.onError(ex -> emitters.remove(emitter));

        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data("{\"status\":\"connected\",\"timestamp\":\"" + Instant.now() + "\"}",
                            MediaType.APPLICATION_JSON));
        } catch (IOException e) {
            emitters.remove(emitter);
        }

        return emitter;
    }

    public void broadcast(String eventName, String rawJsonPayload, boolean storeInHistory) {
        if (storeInHistory) {
            recentNotifications.addFirst(new RealtimeEventDto(
                    eventName,
                    Instant.now().toString(),
                    rawJsonPayload
            ));
            while (recentNotifications.size() > MAX_RECENT_EVENTS) {
                recentNotifications.removeLast();
            }
        }

        if (emitters.isEmpty()) {
            return;
        }

        List<SseEmitter> deadEmitters = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name(eventName)
                        .data(rawJsonPayload, MediaType.APPLICATION_JSON));
            } catch (Exception ex) {
                deadEmitters.add(emitter);
            }
        }
        emitters.removeAll(deadEmitters);
        log.debug("Evento SSE '{}' enviado a {} clientes activos", eventName, emitters.size());
    }

    public List<RealtimeEventDto> getRecentNotifications() {
        return List.copyOf(recentNotifications);
    }

    @Scheduled(fixedRate = 15000)
    public void sendHeartbeat() {
        if (emitters.isEmpty()) {
            return;
        }
        List<SseEmitter> deadEmitters = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().comment("keep-alive"));
            } catch (Exception ex) {
                deadEmitters.add(emitter);
            }
        }
        emitters.removeAll(deadEmitters);
    }
}