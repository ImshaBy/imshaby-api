package by.imsha.rest;

import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.domain.dto.LocalizedParishInfo;
import by.imsha.domain.dto.ParishInfo;
import by.imsha.domain.dto.ParishKeyUpdateInfo;
import by.imsha.domain.dto.ParishStateInfo;
import by.imsha.domain.dto.UpdateEntitiesInfo;
import by.imsha.domain.dto.UpdateEntityInfo;
import by.imsha.infrastructure.persistence.parish.projection.ParishExpirationInfo;
import by.imsha.validation.common.AvailableLocale;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import by.imsha.features.parish.management.service.ParishManagementService;
import by.imsha.features.parish.relevance.service.ParishRelevanceService;

/**
 * Parish services
 */
@RestController
@RequestMapping(value = "/api/parish")
@Validated
@Slf4j
public class ParishController {

    @Autowired
    private ParishManagementService managementService;

    @Autowired
    private ParishRelevanceService relevanceService;

    @PostMapping
    public ResponseEntity<Parish> createParish(@Valid @RequestBody Parish parish) {
        return ResponseEntity.status(HttpStatus.CREATED).body(managementService.createParish(parish));
    }

    @GetMapping("/{parishId}")
    public ResponseEntity<Parish> retrieveParish(@PathVariable("parishId") String parishId) {
        return ResponseEntity.ok(managementService.retrieveParish(parishId));
    }

    @PutMapping("/{parishId}")
    public ResponseEntity<UpdateEntityInfo> updateParish(@PathVariable("parishId") String id, @RequestBody ParishInfo parishInfo) {
        return ResponseEntity.ok(managementService.updateParish(id, parishInfo));
    }

    @GetMapping(value = "/{parishId}/state")
    public ResponseEntity<ParishStateInfo> getParishState(@PathVariable("parishId") String parishId) {
        return ResponseEntity.ok(managementService.getParishState(parishId));
    }

    @PutMapping(value = "/{parishId}/state")
    public ResponseEntity<UpdateEntityInfo> updateParishState(@PathVariable("parishId") String parishId,
                                                              @Valid @RequestBody ParishStateInfo parishStateInfo) {
        return ResponseEntity.ok(managementService.updateParishState(parishId, parishStateInfo));
    }

    @PutMapping(value = "/{parishId}/lang/{locale}")
    public ResponseEntity<UpdateEntityInfo> createLocalizedParish(@PathVariable("parishId") String id,
                                                                  @AvailableLocale(field = "locale", message = "PARISH.001")
                                                                  @PathVariable("locale") Locale locale,
                                                                  @RequestBody @Valid LocalizedParishInfo localizedParishInfo) {
        return ResponseEntity.ok(managementService.createLocalizedParish(id, locale, localizedParishInfo));
    }


    @DeleteMapping("/{parishId}")
    public ResponseEntity<UpdateEntityInfo> removeParish(@PathVariable("parishId") String id,
                                                         @RequestParam(value = "cascade", defaultValue = "false") Boolean cascade) {
        return ResponseEntity.ok(managementService.removeParish(id, cascade));
    }


    @GetMapping("/user/{userId}")
    public ResponseEntity<Parish> retrieveParishByUser(@PathVariable("userId") String userId) {
        return ResponseEntity.ok(managementService.retrieveParishByUser(userId));
    }

    @GetMapping("/expired")
    public ResponseEntity<ParishExpirationInfo> getParishExpirationInfo() {
        return ResponseEntity.ok(relevanceService.getParishExpirationInfo());
    }

    //TODO вынести логику в сервис и тогда покрыть контроллер тестами
    @GetMapping("/week/expired")
    public ResponseEntity<Set<ParishKeyUpdateInfo>> retrieveParishKeysWithExpiredMasses(
            @DateTimeFormat(pattern = "dd-MM-yyyy")
            @RequestParam(value = "date", required = false) LocalDate date) {
        return ResponseEntity.ok(relevanceService.retrieveParishKeysWithExpiredMasses(date));
    }


    @GetMapping
    public ResponseEntity<List<Parish>> filterParishes(@RequestParam("filter") String filter,
                                                       @RequestParam(value = "offset", required = false, defaultValue = "0") int page,
                                                       @RequestParam(value = "limit", required = false, defaultValue = "10") int perPage,
                                                       @RequestParam(value = "sort", required = false, defaultValue = "+name") String sorting) {
        log.info(filter);
        return ResponseEntity.ok(managementService.filterParishes(filter, page, perPage, sorting));
    }

    @PostMapping("/{parishId}/confirm-relevance")
    public ResponseEntity<UpdateEntitiesInfo> confirmRelevance(@PathVariable("parishId") String parishId) {
        return ResponseEntity.ok(relevanceService.confirmRelevance(parishId));
    }

}
