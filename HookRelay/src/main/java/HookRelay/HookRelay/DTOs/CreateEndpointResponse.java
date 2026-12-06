package HookRelay.HookRelay.DTOs;

import java.time.Instant;

public record CreateEndpointResponse(String id,
                                     String tenantId,
                                     String targetUrl,
                                     String signingSecret,
                                     boolean active,
                                     Integer timeoutMs,
                                     Integer maxAttempts,
                                     Instant createdAt) {
}
