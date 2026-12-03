package by.imsha.infrastructure.persistence.mass.listener;

import by.imsha.infrastructure.external.webhook.WebhookClient;

import by.imsha.infrastructure.persistence.webhook.entity.EntityWebhook;
import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.domain.webhook.service.WebhookDomainService;
import by.imsha.utils.ServiceUtils;
import com.google.common.collect.Maps;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.mongodb.core.mapping.event.AfterSaveCallback;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class WebHookListener implements AfterSaveCallback<Mass> {

    private static final Logger systemOutLogger = LoggerFactory.getLogger("SystemOut");

    private final Map<String, LocalDateTime> parishEventTimestamps = Maps.newConcurrentMap();

    @Lazy
    @Autowired
    private WebhookDomainService webhookService;
    @Lazy
    @Autowired
    private WebhookClient webhookClient;

    @Override
    public Mass onAfterSave(Mass mass, Document document, String s) {
        String parishId = mass.getParishId();

        LocalDateTime parishLastModifiedTimeEvent = parishEventTimestamps.get(parishId);
        LocalDateTime massLastModifiedTime = mass.getLastModifiedDate();
        boolean needToFireEvent = parishLastModifiedTimeEvent == null ||
                ServiceUtils.hourDiff(parishLastModifiedTimeEvent, massLastModifiedTime) > 1;
        if (needToFireEvent) {
            log.warn("parishLastModifiedTimeEvent = " + parishLastModifiedTimeEvent);
            log.warn("massLastModifiedTime = " + massLastModifiedTime);
            log.warn("needToFireEvent = " + needToFireEvent);
        }
        if (needToFireEvent) {
            List<EntityWebhook> citiesHooks = webhookService.retrieveCityHooks(mass);
            List<EntityWebhook> parishHooks = webhookService.retrieveParishHooks(mass);

            Flux.fromIterable(citiesHooks)
                    .parallel()
                    .runOn(Schedulers.boundedElastic())
                    .flatMap(it -> webhookClient.send(it.getUrl(), mass))
                    .subscribe(out -> systemOutLogger.trace("Subscriber cities -> {}, thread name : {}", out, Thread.currentThread().getName()));

            Flux.fromIterable(parishHooks)
                    .parallel()
                    .runOn(Schedulers.parallel())
                    .flatMap(it -> webhookClient.send(it.getUrl(), mass))
                    .subscribe(out -> systemOutLogger.trace("Subscriber parish -> {}, thread name : {}", out, Thread.currentThread().getName()));

            parishEventTimestamps.put(parishId, massLastModifiedTime);
        }

        return mass;
    }
}
