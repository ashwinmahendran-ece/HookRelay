package HookRelay.Controller;

import HookRelay.DTOs.CreateEndpointRequest;
import HookRelay.DTOs.CreateEndpointResponse;
import HookRelay.Service.WebhookEndpointService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WebhookEndpointController {

    private final WebhookEndpointService webhookEndpointService;

    public WebhookEndpointController(WebhookEndpointService webhookEndpointService){
        this.webhookEndpointService = webhookEndpointService;
    }

    @PostMapping("/api/endpoints")
    public ResponseEntity<CreateEndpointResponse> createEndpoint(@Valid @RequestBody CreateEndpointRequest createEndpointRequest){
        CreateEndpointResponse response = webhookEndpointService.createEndpoint(createEndpointRequest);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
