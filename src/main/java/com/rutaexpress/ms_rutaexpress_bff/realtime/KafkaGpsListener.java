package com.rutaexpress.ms_rutaexpress_bff.realtime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class KafkaGpsListener {

    private static final Logger log = LoggerFactory.getLogger(KafkaGpsListener.class);
    private final RealtimeHubService hub;

    public KafkaGpsListener(RealtimeHubService hub) {
        this.hub = hub;
    }

    @KafkaListener(
            topics = "${rutaexpress.kafka.gps.topic}",
            groupId = "${spring.kafka.consumer.group-id}",
            autoStartup = "${rutaexpress.realtime.enabled:true}"
    )
    public void onGpsTick(String payload) {
        log.debug("Coordenada GPS Kafka recibida: {}", payload);
        hub.broadcast("gps", payload, false);
    }
}