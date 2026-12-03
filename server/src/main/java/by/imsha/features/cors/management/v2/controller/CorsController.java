package by.imsha.features.cors.management.v2.controller;

import api_specification.by.imsha.server.cors_management.v2.server.api.CorsManagementApiController;
import api_specification.by.imsha.server.cors_management.v2.server.model.Cors;
import api_specification.by.imsha.server.cors_management.v2.server.model.CorsInfo;
import api_specification.by.imsha.server.cors_management.v2.server.model.CorsPage;
import api_specification.by.imsha.server.cors_management.v2.server.model.UpdateEntityInfo;
import by.imsha.features.cors.management.v2.service.CorsService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.context.request.NativeWebRequest;

import static by.imsha.features.cors.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Controller("corsController" + COMPONENT_VERSION)
public class CorsController extends CorsManagementApiController {
    private final CorsService service;

    public CorsController(NativeWebRequest request, CorsService service) {
        super(request);
        this.service = service;
    }

    @Override
    public ResponseEntity<Cors> createCors(CorsInfo input) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createCors(input));
    }

    @Override
    public ResponseEntity<CorsPage> getAllCors(Integer page, Integer size) {
        return ResponseEntity.ok(service.getAllCors(page, size));
    }

    @Override
    public ResponseEntity<Cors> getCors(String id) {
        return ResponseEntity.ok(service.getCors(id));
    }

    @Override
    public ResponseEntity<UpdateEntityInfo> updateCors(String id, CorsInfo input) {
        return ResponseEntity.ok(service.updateCors(id, input));
    }

    @Override
    public ResponseEntity<UpdateEntityInfo> deleteCors(String id) {
        return ResponseEntity.ok(service.deleteCors(id));
    }
}
