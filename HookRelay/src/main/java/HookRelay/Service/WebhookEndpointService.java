package HookRelay.Service;

import HookRelay.DTOs.CreateEndpointRequest;
import HookRelay.DTOs.CreateEndpointResponse;
import HookRelay.Entity.WebhookEndpoint;
import HookRelay.Repository.WebhookEndpointRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class WebhookEndpointService {

    private static final int MIN_TIMEOUT_MS = 500;
    private static final int MAX_TIMEOUT_MS = 30000;
    private static final int MIN_MAX_ATTEMPTS = 1;
    private static final int MAX_MAX_ATTEMPTS = 10;

    private final WebhookEndpointRepository webhookEndpointRepository;
    private final boolean requireHttps;
    private final SecureRandom secureRandom = new SecureRandom();

    public WebhookEndpointService(
            WebhookEndpointRepository webhookEndpointRepository,
            @Value("${hookrelay.security.require-https:false}") boolean requireHttps) {
        this.webhookEndpointRepository = webhookEndpointRepository;
        this.requireHttps = requireHttps;
    }

    public CreateEndpointResponse createEndpoint(CreateEndpointRequest createEndpointRequest) {
        String rawUrl = createEndpointRequest.targetUrl().trim();
        URI targetUri = parseAndValidateUri(rawUrl);
        validateNotInternalAddress(targetUri.getHost());

        int timeoutMs = createEndpointRequest.timeoutMs() != null ? createEndpointRequest.timeoutMs() : 5000;
        int maxAttempts = createEndpointRequest.maxAttempts() != null ? createEndpointRequest.maxAttempts() : 6;

        if (timeoutMs < MIN_TIMEOUT_MS || timeoutMs > MAX_TIMEOUT_MS) {
            throw new IllegalArgumentException("timeoutMs must be between " + MIN_TIMEOUT_MS + " and " + MAX_TIMEOUT_MS);
        }
        if (maxAttempts < MIN_MAX_ATTEMPTS || maxAttempts > MAX_MAX_ATTEMPTS) {
            throw new IllegalArgumentException("maxAttempts must be between " + MIN_MAX_ATTEMPTS + " and " + MAX_MAX_ATTEMPTS);
        }

        return persistEndpoint(createEndpointRequest.tenantId(), rawUrl, timeoutMs, maxAttempts);
    }

    @Transactional
    protected CreateEndpointResponse persistEndpoint(String tenantId, String rawUrl, int timeoutMs, int maxAttempts) {
        if (webhookEndpointRepository.existsByTenantIdAndTargetUrl(tenantId, rawUrl)) {
            throw new IllegalArgumentException("Webhook endpoint already registered for this tenant and target URL");
        }

        String id = "ep_" + UUID.randomUUID().toString().replace("-", "");
        String signingSecret = generateSigningSecret();

        WebhookEndpoint endpoint = new WebhookEndpoint();
        endpoint.setId(id);
        endpoint.setTenantId(tenantId);
        endpoint.setTargetUrl(rawUrl);
        endpoint.setSigningSecret(signingSecret);
        endpoint.setActive(true);
        endpoint.setTimeoutMs(timeoutMs);
        endpoint.setMaxAttempts(maxAttempts);

        WebhookEndpoint saved = webhookEndpointRepository.save(endpoint);

        return new CreateEndpointResponse(
                saved.getId(),
                saved.getTenantId(),
                saved.getTargetUrl(),
                saved.getSigningSecret(),
                saved.isActive(),
                saved.getTimeoutMs(),
                saved.getMaxAttempts(),
                saved.getCreatedAt()
        );
    }

    private URI parseAndValidateUri(String rawUrl) {
        URI targetUri;
        try {
            targetUri = URI.create(rawUrl);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid target URL syntax: " + rawUrl, ex);
        }

        String scheme = targetUri.getScheme();
        if (requireHttps) {
            if (scheme == null || !scheme.equalsIgnoreCase("https")) {
                throw new IllegalArgumentException("Target URL must use https scheme");
            }
        } else if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException("Target URL must use http or https scheme");
        }

        String host = targetUri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("Target URL must include a valid host");
        }

        return targetUri;
    }

    private void validateNotInternalAddress(String host) {
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            for (InetAddress address : addresses) {
                if (address.isLoopbackAddress()
                        || address.isSiteLocalAddress()
                        || address.isLinkLocalAddress()
                        || address.isAnyLocalAddress()
                        || address.isMulticastAddress()) {
                    throw new IllegalArgumentException("Target URL cannot resolve to a private, local, or reserved address");
                }
            }
        } catch (UnknownHostException ex) {
            throw new IllegalArgumentException("Unable to resolve target host: " + host, ex);
        }
    }

    private String generateSigningSecret() {
        byte[] secretBytes = new byte[32];
        secureRandom.nextBytes(secretBytes);
        return "whsec_" + HexFormat.of().formatHex(secretBytes);
    }
}