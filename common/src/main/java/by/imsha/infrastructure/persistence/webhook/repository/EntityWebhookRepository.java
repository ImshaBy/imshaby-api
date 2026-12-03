package by.imsha.infrastructure.persistence.webhook.repository;

import by.imsha.infrastructure.persistence.mongo.repository.QuerableMongoRepository;

import by.imsha.infrastructure.persistence.webhook.entity.EntityWebhook;

import java.util.List;

public interface EntityWebhookRepository extends QuerableMongoRepository<EntityWebhook, String> {
    List<EntityWebhook> findAllByKey(String key);
    List<EntityWebhook> findAllByKeyAndType(String key, String type);

}
