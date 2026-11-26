package com.farmtomarket.shipment.dto;

import java.time.Instant;

public record TrackingEventResponse(
        String status,
        String description,
        String location,
        Instant occurredAt
) {
}
