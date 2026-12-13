package HookRelay.DTOs;

import HookRelay.Enum.AttemptOutcome;

public record WebhookDeliveryResult(
        AttemptOutcome outcome,
        String requestHeaders,
        Integer responseStatus,
        long latencyMs,
        String errorMessage
) {
}