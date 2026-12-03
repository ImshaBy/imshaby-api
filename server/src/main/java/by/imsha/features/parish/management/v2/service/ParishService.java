package by.imsha.features.parish.management.v2.service;

import api_specification.by.imsha.server.parish_management.v2.server.model.CascadeResult;
import api_specification.by.imsha.server.parish_management.v2.server.model.LocalizedParishInfo;
import api_specification.by.imsha.server.parish_management.v2.server.model.Parish;
import api_specification.by.imsha.server.parish_management.v2.server.model.ParishInfo;
import api_specification.by.imsha.server.parish_management.v2.server.model.ParishInput;
import api_specification.by.imsha.server.parish_management.v2.server.model.ParishStateInfo;
import api_specification.by.imsha.server.parish_management.v2.server.model.UpdateEntityInfo;
import by.imsha.features.parish.management.service.ParishManagementService;
import by.imsha.features.parish.management.v2.mapper.ParishMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

import static by.imsha.features.parish.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Service("parishService" + COMPONENT_VERSION)
@RequiredArgsConstructor
public class ParishService {
    private final ParishManagementService scenario;
    private final ParishMapper mapper;

    public Parish createParish(ParishInput input) {
        return mapper.toParish(scenario.createParish(mapper.toInput(input)));
    }

    public Parish retrieveParish(String id) {
        return mapper.toParish(scenario.retrieveParish(id));
    }

    public UpdateEntityInfo updateParish(String id, ParishInfo input) {
        return mapper.toUpdate(scenario.updateParish(id, mapper.toInput(input)));
    }

    public ParishStateInfo getParishState(String id) {
        return mapper.toState(scenario.getParishState(id));
    }

    public UpdateEntityInfo updateParishState(String id, ParishStateInfo input) {
        return mapper.toUpdate(scenario.updateParishState(id, mapper.toInput(input)));
    }

    public UpdateEntityInfo createLocalizedParish(String id, Locale locale, LocalizedParishInfo input) {
        return mapper.toUpdate(scenario.createLocalizedParish(id, locale, mapper.toInput(input)));
    }

    public CascadeResult removeParish(String id, Boolean cascade) {
        return mapper.toCascadeResult(scenario.removeParish(id, cascade));
    }

    public Parish retrieveParishByUser(String id) {
        return mapper.toParish(scenario.retrieveParishByUser(id));
    }

    public List<Parish> filterParishes(String filter, Integer offset, Integer limit, String sort) {
        return mapper.toParishes(scenario.filterParishes(filter, offset, limit, sort));
    }
}
