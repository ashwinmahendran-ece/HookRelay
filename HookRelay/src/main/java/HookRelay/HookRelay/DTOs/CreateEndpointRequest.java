package HookRelay.HookRelay.DTOs;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateEndpointRequest(@NotBlank @Size(max = 64) String tenantId,
                                    @NotBlank @Size(max = 2048) String targetUrl,
                                    @Min(500) @Max(30000) Integer timeoutMs,
                                    @Min(1) @Max(10) Integer maxAttempts) {

}
