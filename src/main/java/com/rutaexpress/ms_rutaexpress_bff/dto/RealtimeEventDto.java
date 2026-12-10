package com.rutaexpress.ms_rutaexpress_bff.dto;

public record RealtimeEventDto(
        String type,
        String timestamp,
        String payload
) {
}