package HookRelay.DTOs;

import java.time.Instant;

public record CreateEventResponse(
        String eventId,
        String tenantId,
        String eventType,
        String status,
        int jobsCreated,
        Instant createdAt
) {
}