package by.imsha.features.webhook.management.v2.service;

import api_specification.by.imsha.server.webhook_management.v2.server.model.EntityWebhook;
import api_specification.by.imsha.server.webhook_management.v2.server.model.UpdateEntityInfo;
import api_specification.by.imsha.server.webhook_management.v2.server.model.WebHookInfo;
import api_specification.by.imsha.server.webhook_management.v2.server.model.WebhookPage;
import by.imsha.features.webhook.management.service.WebHookManagementService;
import by.imsha.features.webhook.management.v2.mapper.WebHookMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static by.imsha.features.webhook.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Service("webHookService" + COMPONENT_VERSION)
@RequiredArgsConstructor
public class WebHookService {
    private final WebHookManagementService scenario;
    private final WebHookMapper mapper;

    public EntityWebhook createCityWebHook(WebHookInfo input) {
        return mapper.toWebhook(scenario.createCityWebHook(mapper.toInput(input)));
    }

    public EntityWebhook createParishWebHook(WebHookInfo input) {
        return mapper.toWebhook(scenario.createParishWebHook(mapper.toInput(input)));
    }

    public WebhookPage getAllHooks(Integer page, Integer size) {
        return mapper.toPage(scenario.getAllHooks(page, size));
    }

    public EntityWebhook getHook(String id) {
        return mapper.toWebhook(scenario.getHook(id));
    }

    public UpdateEntityInfo deleteHook(String id) {
        return mapper.toUpdate(scenario.deleteHook(id));
    }
}
