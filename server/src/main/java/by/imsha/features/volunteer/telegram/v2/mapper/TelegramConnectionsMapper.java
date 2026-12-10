package by.imsha.features.volunteer.telegram.v2.mapper;

import api_specification.by.imsha.server.volunteer_telegram.v2.server.model.TelegramConnectionsResponse;
import by.imsha.domain.volunteer.service.TelegramConnectionDomainService.TelegramConnections;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import static by.imsha.features.volunteer.telegram.v2.FeatureMetadata.COMPONENT_VERSION;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        implementationName = "telegramConnectionsMapper" + COMPONENT_VERSION)
public interface TelegramConnectionsMapper {
    TelegramConnectionsResponse toResponse(TelegramConnections connections);
}
