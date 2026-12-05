package by.imsha.features.parish.relevance.v2.mapper;

import api_specification.by.imsha.server.parish_relevance.v2.server.model.ParishExpirationData;
import api_specification.by.imsha.server.parish_relevance.v2.server.model.ParishExpirationInfo;
import api_specification.by.imsha.server.parish_relevance.v2.server.model.UpdateEntitiesInfo;
import by.imsha.serializers.CustomLocalDateTimeSerializer;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import static by.imsha.features.parish.relevance.v2.FeatureMetadata.COMPONENT_VERSION;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        implementationName = "parishRelevanceMapper" + COMPONENT_VERSION,
        uses = CustomLocalDateTimeSerializer.class)
public interface ParishRelevanceMapper {
    ParishExpirationInfo toExpiration(by.imsha.infrastructure.persistence.parish.projection.ParishExpirationInfo source);

    ParishExpirationData toExpirationData(by.imsha.infrastructure.persistence.parish.projection.ParishExpirationInfo.ParishData source);

    UpdateEntitiesInfo toUpdate(by.imsha.domain.dto.UpdateEntitiesInfo source);
}
