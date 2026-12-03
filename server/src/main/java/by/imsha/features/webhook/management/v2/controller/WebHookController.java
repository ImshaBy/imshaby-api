package by.imsha.features.webhook.management.v2.controller;

import api_specification.by.imsha.server.webhook_management.v2.server.api.WebhookManagementApiController;
import api_specification.by.imsha.server.webhook_management.v2.server.model.EntityWebhook;
import api_specification.by.imsha.server.webhook_management.v2.server.model.UpdateEntityInfo;
import api_specification.by.imsha.server.webhook_management.v2.server.model.WebHookInfo;
import api_specification.by.imsha.server.webhook_management.v2.server.model.WebhookPage;
import by.imsha.features.webhook.management.v2.service.WebHookService;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.context.request.NativeWebRequest;

import static by.imsha.features.webhook.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Controller("webHookController" + COMPONENT_VERSION)
public class WebHookController extends WebhookManagementApiController {
    private final WebHookService service;

    public WebHookController(NativeWebRequest request, WebHookService service) {
        super(request);
        this.service = service;
    }

    @Override
    public ResponseEntity<EntityWebhook> createCityWebHook(WebHookInfo input) {
        return ResponseEntity.ok(service.createCityWebHook(input));
    }

    @Override
    public ResponseEntity<EntityWebhook> createParishWebHook(WebHookInfo input) {
        return ResponseEntity.ok(service.createParishWebHook(input));
    }

    @Override
    public ResponseEntity<WebhookPage> getAllHooks(Integer page, Integer size) {
        return ResponseEntity.ok(service.getAllHooks(page, size));
    }

    @Override
    public ResponseEntity<EntityWebhook> getHook(String id) {
        return ResponseEntity.ok(service.getHook(id));
    }

    @Override
    public ResponseEntity<UpdateEntityInfo> deleteHook(String id) {
        return ResponseEntity.ok(service.deleteHook(id));
    }
}
