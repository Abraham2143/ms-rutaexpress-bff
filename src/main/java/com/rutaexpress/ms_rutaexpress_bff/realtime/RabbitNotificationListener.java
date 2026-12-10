package com.rutaexpress.ms_rutaexpress_bff.realtime;

import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class RabbitNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(RabbitNotificationListener.class);
    private final RealtimeHubService hub;

    public RabbitNotificationListener(RealtimeHubService hub) {
        this.hub = hub;
    }

    @RabbitListener(queues = "${rutaexpress.rabbit.email.queue}", autoStartup = "${rutaexpress.realtime.enabled:true}")
    public void onEmailNotification(Message message) {
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        log.info("Notificación RabbitMQ [q.cmd.email] recibida: {}", payload);
        hub.broadcast("notification", payload, true);
    }

    @RabbitListener(queues = "${rutaexpress.rabbit.warehouse.queue}", autoStartup = "${rutaexpress.realtime.enabled:true}")
    public void onWarehouseTicket(Message message) {
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        log.info("Notificación RabbitMQ [q.cmd.warehouse] recibida: {}", payload);
        hub.broadcast("warehouse", payload, true);
    }

    @RabbitListener(queues = "${rutaexpress.rabbit.label.queue}", autoStartup = "${rutaexpress.realtime.enabled:true}")
    public void onLabelGenerated(Message message) {
        String payload = new String(message.getBody(), StandardCharsets.UTF_8);
        log.info("Notificación RabbitMQ [q.cmd.label] recibida: {}", payload);
        hub.broadcast("label", payload, true);
    }
}