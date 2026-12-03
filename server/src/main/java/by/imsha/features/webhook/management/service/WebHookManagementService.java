package by.imsha.features.webhook.management.service;

import by.imsha.infrastructure.persistence.webhook.entity.EntityWebhook;
import by.imsha.domain.dto.UpdateEntityInfo;
import by.imsha.domain.dto.WebHookInfo;
import by.imsha.exception.ResourceNotFoundException;
import by.imsha.domain.webhook.service.WebhookDomainService;
import org.springframework.data.domain.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WebHookManagementService {

    private final WebhookDomainService entityWebhookService;

    public EntityWebhook createCityWebHook(WebHookInfo webHookInfo) {
        return entityWebhookService.createCityWebHook(webHookInfo);
    }

    public EntityWebhook createParishWebHook(WebHookInfo webHookInfo) {
        return entityWebhookService.createParishWebHook(webHookInfo);
    }

    public Page<EntityWebhook> getAllHooks(int page, int size) {
        return this.entityWebhookService.getAllHooks(page, size);
    }

    public EntityWebhook getHook(String id) {
        return this.entityWebhookService.retrieveHook(id)

                .orElseThrow(ResourceNotFoundException::new);
    }

    public UpdateEntityInfo deleteHook(String id) {
        if (!this.entityWebhookService.retrieveHook(id).isPresent()) {
            throw new ResourceNotFoundException();
        }

        this.entityWebhookService.removeHook(id);

        return new UpdateEntityInfo(id, UpdateEntityInfo.STATUS.DELETED);
    }
}
