package com.rutaexpress.ms_rutaexpress_bff.realtime;

import java.util.List;

import com.rutaexpress.ms_rutaexpress_bff.dto.RealtimeEventDto;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/realtime")
public class RealtimeController {

    private final RealtimeHubService hub;

    public RealtimeController(RealtimeHubService hub) {
        this.hub = hub;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return hub.subscribe();
    }

    @GetMapping("/recent")
    public List<RealtimeEventDto> recent() {
        return hub.getRecentNotifications();
    }
}