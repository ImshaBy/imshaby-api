package by.imsha.features.cors.management.v2.service;

import api_specification.by.imsha.server.cors_management.v2.server.model.Cors;
import api_specification.by.imsha.server.cors_management.v2.server.model.CorsInfo;
import api_specification.by.imsha.server.cors_management.v2.server.model.CorsPage;
import api_specification.by.imsha.server.cors_management.v2.server.model.UpdateEntityInfo;
import by.imsha.features.cors.management.service.CorsManagementService;
import by.imsha.features.cors.management.v2.mapper.CorsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static by.imsha.features.cors.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Service("corsService" + COMPONENT_VERSION)
@RequiredArgsConstructor
public class CorsService {
    private final CorsManagementService scenario;
    private final CorsMapper mapper;

    public Cors createCors(CorsInfo input) {
        return mapper.toCors(scenario.createCors(mapper.toInput(input)));
    }

    public CorsPage getAllCors(Integer page, Integer size) {
        return mapper.toPage(scenario.getAllCors(page, size));
    }

    public Cors getCors(String id) {
        return mapper.toCors(scenario.getCors(id));
    }

    public UpdateEntityInfo updateCors(String id, CorsInfo input) {
        return mapper.toUpdate(scenario.updateCors(id, mapper.toInput(input)));
    }

    public UpdateEntityInfo deleteCors(String id) {
        return mapper.toUpdate(scenario.deleteCors(id));
    }
}
