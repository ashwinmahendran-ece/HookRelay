package HookRelay.DTOs;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateEventRequest(
        @NotBlank @Size(max = 64) String tenantId,
        @NotBlank @Size(max = 128) String eventType,
        @Size(max = 128) String idempotencyKey,
        @NotBlank String payloadJson
) {
}