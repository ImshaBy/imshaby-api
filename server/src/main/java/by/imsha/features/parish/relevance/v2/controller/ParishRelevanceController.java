package by.imsha.features.parish.relevance.v2.controller;

import api_specification.by.imsha.server.parish_relevance.v2.server.api.ParishRelevanceApiController;
import api_specification.by.imsha.server.parish_relevance.v2.server.model.ParishExpirationInfo;
import api_specification.by.imsha.server.parish_relevance.v2.server.model.ParishKeyUpdateInfo;
import api_specification.by.imsha.server.parish_relevance.v2.server.model.UpdateEntitiesInfo;
import by.imsha.features.parish.relevance.v2.service.ParishRelevanceApiService;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.context.request.NativeWebRequest;

import java.time.LocalDate;
import java.util.Set;

import static by.imsha.features.parish.relevance.v2.FeatureMetadata.COMPONENT_VERSION;

@Controller("parishRelevanceController" + COMPONENT_VERSION)
public class ParishRelevanceController extends ParishRelevanceApiController {
    private final ParishRelevanceApiService service;

    public ParishRelevanceController(NativeWebRequest request, ParishRelevanceApiService service) {
        super(request);
        this.service = service;
    }

    @Override
    public ResponseEntity<ParishExpirationInfo> getParishExpirationInfo() {
        return ResponseEntity.ok(service.getParishExpirationInfo());
    }

    @Override
    public ResponseEntity<Set<ParishKeyUpdateInfo>> retrieveParishKeysWithExpiredMasses(LocalDate date) {
        return ResponseEntity.ok(service.retrieveParishKeysWithExpiredMasses(date));
    }

    @Override
    public ResponseEntity<UpdateEntitiesInfo> confirmRelevance(String id) {
        return ResponseEntity.ok(service.confirmRelevance(id));
    }
}
