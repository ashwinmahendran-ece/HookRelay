package HookRelay.DTOs;

public record ClaimedJobSnapshot(
        String jobId,
        String workerId,
        int attemptNumber,
        int maxAttempts,
        String eventId,
        String eventType,
        String payloadJson,
        String endpointId,
        String targetUrl,
        String signingSecret,
        boolean endpointActive,
        int timeoutMs
) {
}