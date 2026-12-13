package HookRelay.Service;

import HookRelay.DTOs.CreateEventRequest;
import HookRelay.DTOs.CreateEventResponse;
import HookRelay.Entity.DeliveryJob;
import HookRelay.Entity.WebhookEndpoint;
import HookRelay.Entity.WebhookEvent;
import HookRelay.Enum.JobStatus;
import HookRelay.Repository.DeliveryJobRepository;
import HookRelay.Repository.WebhookEndpointRepository;
import HookRelay.Repository.WebhookEventRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class WebhookEventService {

    private final WebhookEventRepository webhookEventRepository;
    private final WebhookEndpointRepository webhookEndpointRepository;
    private final DeliveryJobRepository deliveryJobRepository;
    private final ObjectMapper objectMapper;

    public WebhookEventService(
            WebhookEventRepository webhookEventRepository,
            WebhookEndpointRepository webhookEndpointRepository,
            DeliveryJobRepository deliveryJobRepository,
            ObjectMapper objectMapper
    ) {
        this.webhookEventRepository = webhookEventRepository;
        this.webhookEndpointRepository = webhookEndpointRepository;
        this.deliveryJobRepository = deliveryJobRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CreateEventResponse ingestEvent(CreateEventRequest request, String headerIdempotencyKey) {
        String tenantId = request.tenantId().trim();
        String eventType = request.eventType().trim();
        String normalizedPayload = validateAndNormalizeJson(request.payloadJson());
        String effectiveKey = resolveIdempotencyKey(request.idempotencyKey(), headerIdempotencyKey);

        if (effectiveKey != null) {
            Optional<WebhookEvent> existing = webhookEventRepository.findByTenantIdAndIdempotencyKey(tenantId, effectiveKey);
            if (existing.isPresent()) {
                WebhookEvent event = existing.get();
                int existingJobs = (int) deliveryJobRepository.countByEvent_Id(event.getId());
                return toResponse(event, existingJobs);
            }
        }

        WebhookEvent event = new WebhookEvent(
                "evt_" + UUID.randomUUID().toString().replace("-", ""),
                tenantId,
                eventType,
                effectiveKey,
                normalizedPayload
        );

        WebhookEvent savedEvent;
        try {
            savedEvent = webhookEventRepository.saveAndFlush(event);
        } catch (DataIntegrityViolationException ex) {
            if (effectiveKey != null) {
                WebhookEvent racedEvent = webhookEventRepository
                        .findByTenantIdAndIdempotencyKey(tenantId, effectiveKey)
                        .orElseThrow(() -> ex);
                int existingJobs = (int) deliveryJobRepository.countByEvent_Id(racedEvent.getId());
                return toResponse(racedEvent, existingJobs);
            }
            throw ex;
        }

        List<WebhookEndpoint> activeEndpoints = webhookEndpointRepository.findByTenantIdAndActiveTrue(tenantId);
        Instant now = Instant.now();

        List<DeliveryJob> jobs = activeEndpoints.stream()
                .map(endpoint -> new DeliveryJob(
                        "job_" + UUID.randomUUID().toString().replace("-", ""),
                        savedEvent,
                        endpoint,
                        JobStatus.PENDING,
                        0,
                        endpoint.getMaxAttempts(),
                        now
                ))
                .toList();

        if (!jobs.isEmpty()) {
            deliveryJobRepository.saveAll(jobs);
        }

        return toResponse(savedEvent, jobs.size());
    }

    private String resolveIdempotencyKey(String bodyKey, String headerKey) {
        if (headerKey != null && !headerKey.isBlank()) {
            return headerKey.trim();
        }
        if (bodyKey != null && !bodyKey.isBlank()) {
            return bodyKey.trim();
        }
        return null;
    }

    private String validateAndNormalizeJson(String rawJson) {
        try {
            JsonNode tree = objectMapper.readTree(rawJson);
            if (tree == null || tree.isMissingNode()) {
                throw new IllegalArgumentException("payloadJson must be valid JSON");
            }
            return objectMapper.writeValueAsString(tree);
        } catch (JacksonException ex) {
            throw new IllegalArgumentException("payloadJson must be valid JSON: " + ex.getMessage(), ex);
        }
    }

    private CreateEventResponse toResponse(WebhookEvent event, int jobsCreated) {
        return new CreateEventResponse(
                event.getId(),
                event.getTenantId(),
                event.getEventType(),
                "ACCEPTED",
                jobsCreated,
                event.getCreatedAt()
        );
    }
}