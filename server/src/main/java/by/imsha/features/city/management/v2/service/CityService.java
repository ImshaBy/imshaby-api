package by.imsha.features.city.management.v2.service;

import api_specification.by.imsha.server.city_management.v2.server.model.City;
import api_specification.by.imsha.server.city_management.v2.server.model.CityInfo;
import api_specification.by.imsha.server.city_management.v2.server.model.CityPage;
import api_specification.by.imsha.server.city_management.v2.server.model.LocalizedCityInfo;
import api_specification.by.imsha.server.city_management.v2.server.model.UpdateEntityInfo;
import by.imsha.features.city.management.service.CityManagementService;
import by.imsha.features.city.management.v2.mapper.CityMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Locale;

import static by.imsha.features.city.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Service("cityService" + COMPONENT_VERSION)
@RequiredArgsConstructor
public class CityService {
    private final CityManagementService scenario;
    private final CityMapper mapper;

    public City createCity(CityInfo city) {
        return mapper.toCity(scenario.createCity(mapper.toInput(city)));
    }

    public UpdateEntityInfo createLocalizedCity(String id, Locale locale, LocalizedCityInfo cityInfo) {
        return mapper.toUpdate(scenario.createLocalizedCity(mapper.toInput(cityInfo), id, locale));
    }

    public CityPage getAllCity(Integer page, Integer size) {
        return mapper.toPage(scenario.getAllCity(page, size));
    }

    public City getCity(String id) {
        return mapper.toCity(scenario.getCity(id));
    }

    public UpdateEntityInfo updateCity(String id, CityInfo cityInfo) {
        return mapper.toUpdate(scenario.updateCity(id, mapper.toInput(cityInfo)));
    }

    public UpdateEntityInfo deleteCity(String id) {
        return mapper.toUpdate(scenario.deleteCity(id));
    }
}
