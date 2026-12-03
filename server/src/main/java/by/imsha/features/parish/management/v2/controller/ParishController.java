package by.imsha.features.parish.management.v2.controller;

import api_specification.by.imsha.server.parish_management.v2.server.api.ParishManagementApiController;
import api_specification.by.imsha.server.parish_management.v2.server.model.CascadeResult;
import api_specification.by.imsha.server.parish_management.v2.server.model.LocalizedParishInfo;
import api_specification.by.imsha.server.parish_management.v2.server.model.Parish;
import api_specification.by.imsha.server.parish_management.v2.server.model.ParishInfo;
import api_specification.by.imsha.server.parish_management.v2.server.model.ParishInput;
import api_specification.by.imsha.server.parish_management.v2.server.model.ParishStateInfo;
import api_specification.by.imsha.server.parish_management.v2.server.model.UpdateEntityInfo;
import by.imsha.features.parish.management.v2.service.ParishService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.context.request.NativeWebRequest;

import java.util.List;
import java.util.Locale;

import static by.imsha.features.parish.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Controller("parishController" + COMPONENT_VERSION)
public class ParishController extends ParishManagementApiController {
    private final ParishService service;

    public ParishController(NativeWebRequest request, ParishService service) {
        super(request);
        this.service = service;
    }

    @Override
    public ResponseEntity<Parish> createParish(ParishInput input) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createParish(input));
    }

    @Override
    public ResponseEntity<Parish> retrieveParish(String id) {
        return ResponseEntity.ok(service.retrieveParish(id));
    }

    @Override
    public ResponseEntity<UpdateEntityInfo> updateParish(String id, ParishInfo input) {
        return ResponseEntity.ok(service.updateParish(id, input));
    }

    @Override
    public ResponseEntity<ParishStateInfo> getParishState(String id) {
        return ResponseEntity.ok(service.getParishState(id));
    }

    @Override
    public ResponseEntity<UpdateEntityInfo> updateParishState(String id, ParishStateInfo input) {
        return ResponseEntity.ok(service.updateParishState(id, input));
    }

    @Override
    public ResponseEntity<UpdateEntityInfo> createLocalizedParish(String id, Locale locale, LocalizedParishInfo input) {
        return ResponseEntity.ok(service.createLocalizedParish(id, locale, input));
    }

    @Override
    public ResponseEntity<CascadeResult> removeParish(String id, Boolean cascade) {
        return ResponseEntity.ok(service.removeParish(id, cascade));
    }

    @Override
    public ResponseEntity<Parish> retrieveParishByUser(String id) {
        return ResponseEntity.ok(service.retrieveParishByUser(id));
    }

    @Override
    public ResponseEntity<List<Parish>> filterParishes(String filter, Integer offset, Integer limit, String sort) {
        return ResponseEntity.ok(service.filterParishes(filter, offset, limit, sort));
    }
}
