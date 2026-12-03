package by.imsha.features.city.management.v2.controller;

import api_specification.by.imsha.server.city_management.v2.server.api.CityManagementApiController;
import api_specification.by.imsha.server.city_management.v2.server.model.City;
import api_specification.by.imsha.server.city_management.v2.server.model.CityInfo;
import api_specification.by.imsha.server.city_management.v2.server.model.CityPage;
import api_specification.by.imsha.server.city_management.v2.server.model.LocalizedCityInfo;
import api_specification.by.imsha.server.city_management.v2.server.model.UpdateEntityInfo;
import by.imsha.features.city.management.v2.service.CityService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.context.request.NativeWebRequest;

import java.util.Locale;

import static by.imsha.features.city.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Controller("cityController" + COMPONENT_VERSION)
public class CityController extends CityManagementApiController {
    private final CityService service;

    public CityController(NativeWebRequest request, CityService service) {
        super(request);
        this.service = service;
    }

    @Override
    public ResponseEntity<City> createCity(CityInfo city) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createCity(city));
    }

    @Override
    public ResponseEntity<UpdateEntityInfo> createLocalizedCity(String id, Locale locale, LocalizedCityInfo cityInfo) {
        return ResponseEntity.ok(service.createLocalizedCity(id, locale, cityInfo));
    }

    @Override
    public ResponseEntity<CityPage> getAllCity(Integer page, Integer size) {
        return ResponseEntity.ok(service.getAllCity(page, size));
    }

    @Override
    public ResponseEntity<City> getCity(String id) {
        return ResponseEntity.ok(service.getCity(id));
    }

    @Override
    public ResponseEntity<UpdateEntityInfo> updateCity(String id, CityInfo cityInfo) {
        return ResponseEntity.ok(service.updateCity(id, cityInfo));
    }

    @Override
    public ResponseEntity<UpdateEntityInfo> deleteCity(String id) {
        return ResponseEntity.ok(service.deleteCity(id));
    }
}
