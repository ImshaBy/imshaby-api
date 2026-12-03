package by.imsha.domain.webhook.service;

import by.imsha.domain.parish.service.ParishDomainService;

import by.imsha.domain.city.service.CityDomainService;

import by.imsha.infrastructure.persistence.city.entity.City;
import by.imsha.infrastructure.persistence.webhook.entity.EntityWebhook;
import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.domain.dto.EntityWebHookType;
import by.imsha.domain.dto.WebHookInfo;
import by.imsha.infrastructure.persistence.webhook.service.WebhookPersistenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
public class WebhookDomainService {

    private static final Logger log = LoggerFactory.getLogger(WebhookDomainService.class);

    @Autowired
    private WebhookPersistenceService persistence;

    @Autowired
    private CityDomainService cityService;

    @Autowired
    private ParishDomainService parishService;

    public EntityWebhook createCityWebHook(WebHookInfo webHookInfoOptional){
        return createWebHook(Optional.ofNullable(webHookInfoOptional), EntityWebHookType.CITY).get();
    }

    public EntityWebhook createParishWebHook(WebHookInfo webHookInfoOptional){
        return createWebHook(Optional.ofNullable(webHookInfoOptional), EntityWebHookType.PARISH).get();
    }


    private Optional<EntityWebhook> createWebHook(Optional<WebHookInfo> webHookInfoOptional, EntityWebHookType type){
        EntityWebhook result = null;
        if(webHookInfoOptional.isPresent()){
            EntityWebhook wh = EntityWebhook.builder()
                    .type(type.getType())
                    .key(webHookInfoOptional.get().getKey())
                    .url(webHookInfoOptional.get().getUrl())
                    .build();
            result = createWebhook(wh);
        }
        return Optional.of(result);
    }

    private EntityWebhook createWebhook(EntityWebhook wh){
        return this.persistence.save(wh);
    }

    public List<EntityWebhook> retrieveCityHooks(Mass mass){
        Optional<City> city = cityService.retrieveCity(mass.getCityId());
        if(city.isPresent()) {
            String key = city.get().getKey();
            if (key != null) {
                return retrieveHooks(key, EntityWebHookType.CITY.getType());
            }
        }
        log.warn("Key is not configured for CITY, id: %s ", mass.getCityId());
        return Collections.emptyList();
    }

    public List<EntityWebhook> retrieveParishHooks(Mass mass){
        Optional<Parish> parish = parishService.getParish(mass.getParishId());
        if(parish.isPresent()) {
            String key = parish.get().getKey();
            if (key != null) {
                return retrieveHooks(key, EntityWebHookType.PARISH.getType());
            }
        }
        log.warn("Key is not configured for PARISH, id: %s ", mass.getParishId());
        return Collections.emptyList();
    }

    private List<EntityWebhook> retrieveHooks(String key, String type){
        return persistence.findAllByKeyAndType(key, type);
    }


    @Cacheable(cacheNames = "webhookCache")
    public Optional<EntityWebhook> retrieveHook(String id) {
        return this.persistence.findById(id);
    }

    @CacheEvict(cacheNames = "webhookCache")
    public void removeHook(String id) {
        this.persistence.deleteById(id);
    }

    public Page<EntityWebhook> getAllHooks(int page, int size) {
        return persistence.findAll(page, size);
    }
}
