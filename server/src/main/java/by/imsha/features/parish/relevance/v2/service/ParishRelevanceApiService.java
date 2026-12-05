package by.imsha.features.parish.relevance.v2.service;

import api_specification.by.imsha.server.parish_relevance.v2.server.model.ParishExpirationInfo;
import api_specification.by.imsha.server.parish_relevance.v2.server.model.UpdateEntitiesInfo;
import by.imsha.features.parish.relevance.service.ParishRelevanceService;
import by.imsha.features.parish.relevance.v2.mapper.ParishRelevanceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static by.imsha.features.parish.relevance.v2.FeatureMetadata.COMPONENT_VERSION;

@Service("parishRelevanceApiService" + COMPONENT_VERSION)
@RequiredArgsConstructor
public class ParishRelevanceApiService {
    private final ParishRelevanceService scenario;
    private final ParishRelevanceMapper mapper;

    public ParishExpirationInfo getParishExpirationInfo() {
        return mapper.toExpiration(scenario.getParishExpirationInfo());
    }

    public UpdateEntitiesInfo confirmRelevance(String id) {
        return mapper.toUpdate(scenario.confirmRelevance(id));
    }
}
