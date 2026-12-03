package by.imsha.infrastructure.persistence.webhook.service;

import by.imsha.infrastructure.persistence.webhook.entity.EntityWebhook;
import by.imsha.infrastructure.persistence.webhook.repository.EntityWebhookRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class WebhookPersistenceService {
    private final EntityWebhookRepository repository;

    public EntityWebhook save(EntityWebhook webhook) {
        return repository.save(webhook);
    }

    public Optional<EntityWebhook> findById(String id) {
        return repository.findById(id);
    }

    public Page<EntityWebhook> findAll(int page, int size) {
        return repository.findAll(PageRequest.of(page, size));
    }

    public List<EntityWebhook> findAllByKeyAndType(String key, String type) {
        return repository.findAllByKeyAndType(key, type);
    }

    public void deleteById(String id) {
        repository.deleteById(id);
    }
}
