package by.imsha.features.webhook.management.v2.mapper;

import api_specification.by.imsha.server.webhook_management.v2.server.model.EntityWebhook;
import api_specification.by.imsha.server.webhook_management.v2.server.model.WebHookInfo;
import api_specification.by.imsha.server.webhook_management.v2.server.model.WebhookPage;
import api_specification.by.imsha.server.webhook_management.v2.server.model.WebhookPagePageable;
import api_specification.by.imsha.server.webhook_management.v2.server.model.UpdateEntityInfo;
import by.imsha.features.common.mapper.PageSortMapper;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static by.imsha.features.webhook.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        implementationName = "webHookMapper" + COMPONENT_VERSION,
        uses = PageSortMapper.class)
public interface WebHookMapper {
    by.imsha.domain.dto.WebHookInfo toInput(WebHookInfo input);

    EntityWebhook toWebhook(by.imsha.infrastructure.persistence.webhook.entity.EntityWebhook source);

    @Mapping(target = "content", expression = "java(toItems(source.getContent()))")
    WebhookPage toPage(Page<by.imsha.infrastructure.persistence.webhook.entity.EntityWebhook> source);

    List<EntityWebhook> toItems(List<by.imsha.infrastructure.persistence.webhook.entity.EntityWebhook> source);

    WebhookPagePageable toPageable(Pageable source);

    UpdateEntityInfo toUpdate(by.imsha.domain.dto.UpdateEntityInfo source);
}
