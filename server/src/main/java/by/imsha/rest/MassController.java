package by.imsha.rest;

import by.imsha.domain.DeprecatedMass;
import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.domain.dto.*;
import by.imsha.exception.InvalidDateIntervalException;
import by.imsha.exception.ResourceNotFoundException;
import by.imsha.features.mass.map.MassMapService;
import by.imsha.features.mass.week.IndexedMassWeekService;
import by.imsha.features.mass.week.MassWeekService;
import by.imsha.properties.ImshaProperties;
import by.imsha.rest.dto.MassCoordinatesResponse;
import by.imsha.features.city.selection.DefaultCityService;
import by.imsha.service.DeprecatedMassService;
import by.imsha.domain.parish.service.ParishDomainService;
import by.imsha.utils.DateTimeProvider;
import by.imsha.utils.UserLocaleHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import jakarta.validation.Valid;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Triple;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.*;



/**
 * @author Alena Misan
 */

@RestController
@RequestMapping(value = "/api/mass")
public class MassController {

    @Autowired
    private DeprecatedMassService deprecatedMassService;

    @Autowired
    private ParishDomainService parishService;

    @Autowired
    private DefaultCityService defaultCityService;

    @Autowired
    private DateTimeProvider dateTimeProvider;

    @Autowired
    private ImshaProperties imshaProperties;

    @Autowired
    private MassMapService massMapService;

    @Autowired
    private IndexedMassWeekService indexedMassWeekService;

    @Autowired
    private MassWeekService massWeekService;

    @PostMapping
    public ResponseEntity<DeprecatedMass> createMass(@Valid @RequestBody final DeprecatedMass mass) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(deprecatedMassService.createMass(mass));
    }

    @GetMapping("/{massId}")
    public ResponseEntity<DeprecatedMass> retrieveMass(@PathVariable("massId") final String id) {
        return deprecatedMassService.getMass(id)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResourceNotFoundException("resource not found"));
    }

    @PutMapping("/{massId}")
    public ResponseEntity<UpdateEntityInfo> updateMass(@PathVariable("massId") String id,
                                                       @Valid @RequestBody DeprecatedMass mass) {
        mass.setId(id);
        final DeprecatedMass updatedMass = deprecatedMassService.updateMass(mass);

        return ResponseEntity.ok(
                new UpdateEntityInfo(updatedMass.getId(), UpdateEntityInfo.STATUS.UPDATED)
        );
    }


    @Deprecated
    @Operation(deprecated = true, description = "Аналога в v2 нет: использование в приложениях не найдено.")
    @PutMapping("/refresh/{massId}")
    public ResponseEntity<UpdateEntityInfo> refreshMass(@PathVariable("massId") final String id, @RequestBody(required = false) UpdateMassInfo massInfo) {
        final DeprecatedMass updatedMass = deprecatedMassService.refreshMass(id, massInfo);

        return ResponseEntity.ok(
                new UpdateEntityInfo(updatedMass.getId(), UpdateEntityInfo.STATUS.UPDATED)
        );
    }

    //TODO Нужно использовать /api/parish/{parishId}/confirm-relevance
    @Deprecated
    @PutMapping(params = "parishId")
    public ResponseEntity<UpdateEntitiesInfo> refreshMasses(@RequestParam("parishId") String parishId) {

        Parish parish = parishService.getParishForUpdate(parishId).orElseThrow(ResourceNotFoundException::new);
        parish.setLastConfirmRelevance(dateTimeProvider.nowSystemDefaultZone());
        parishService.updateParish(parish);

        return ResponseEntity.ok(
                new UpdateEntitiesInfo(Collections.singletonList(parish.getId()),
                        UpdateEntitiesInfo.STATUS.UPDATED)
        );
    }


    @DeleteMapping("/{massId}")
    public ResponseEntity<UpdateEntityInfo> removeMass(@PathVariable("massId") String id) {
        deprecatedMassService.removeMass(id);

        return ResponseEntity.ok(
                new UpdateEntityInfo(id, UpdateEntityInfo.STATUS.DELETED)
        );
    }

    @DeleteMapping(path = "/{massId}", params = "from")
    public ResponseEntity<List<UpdateEntityInfo>> removeMassByTimeInterval(@PathVariable("massId") String id,
                                                                           @DateTimeFormat(pattern = "dd-MM-yyyy")
                                                                           @RequestParam("from") LocalDate fromDate,
                                                                           @DateTimeFormat(pattern = "dd-MM-yyyy")
                                                                           @RequestParam(name = "to", required = false) LocalDate toDate) {
        if (toDate != null && fromDate.isAfter(toDate)) {
            throw new InvalidDateIntervalException("Invalid dates", "from", "MASS.012");
        }

        Triple<String, String, String> removalResult = deprecatedMassService.removeMassInterval(id, fromDate, toDate);
        List<UpdateEntityInfo> updateEntityInfos = new ArrayList<>();
        String infoId = removalResult.getLeft();
        if (infoId != null) {
            updateEntityInfos.add(new UpdateEntityInfo(infoId, UpdateEntityInfo.STATUS.UPDATED));
        }
        infoId = removalResult.getMiddle();
        if (infoId != null) {
            updateEntityInfos.add(new UpdateEntityInfo(infoId, UpdateEntityInfo.STATUS.CREATED));
        }
        infoId = removalResult.getRight();
        if (infoId != null) {
            updateEntityInfos.add(new UpdateEntityInfo(infoId, UpdateEntityInfo.STATUS.DELETED));
        }
        return ResponseEntity.ok(updateEntityInfos);
    }

    @Deprecated
    @Operation(deprecated = true, description = "Аналога в v2 нет: использование в приложениях не найдено.")
    @DeleteMapping(params = "parishId")
    public ResponseEntity<UpdateEntitiesInfo> removeMasses(@RequestParam(value = "parishId") String parishId) {
        if (!this.parishService.getParish(parishId).isPresent()) {
            throw new ResourceNotFoundException("resource not found");
        }

        final List<String> deletedIds = deprecatedMassService.removeMasses(parishId);

        return ResponseEntity.ok(
                new UpdateEntitiesInfo(deletedIds,
                        UpdateEntitiesInfo.STATUS.DELETED)
        );
    }

    @GetMapping("/map")
    public ResponseEntity<MassCoordinatesResponse> map(@RequestParam(value = "dateTimeFrom")
                                                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                                                       OffsetDateTime dateTimeFrom,
                                                       @RequestParam(value = "dateTimeTo", required = false)
                                                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                                                       OffsetDateTime dateTimeTo
    ) {

        return ResponseEntity.ok(massMapService.search(dateTimeFrom, dateTimeTo,
                UserLocaleHolder.getUserLocale().orElse("")));
    }

    @GetMapping("/week-indexed")
    public ResponseEntity<MassSchedule> weekMassesFromMeilisearch(@CookieValue(value = "cityId", required = false) String cityId,
                                                                  @DateTimeFormat(pattern = "dd-MM-yyyy")
                                                                  @RequestParam(value = "date", required = false) LocalDate date,
                                                                  @RequestParam(value = "parishId", required = false) String parishId,
                                                                  @RequestParam(value = "online", defaultValue = "false") boolean onlineOnly,
                                                                  @RequestParam(value = "rorate", defaultValue = "false") boolean rorateOnly) {
        return ResponseEntity.ok(indexedMassWeekService.search(cityId, date, parishId, onlineOnly, rorateOnly));
    }

    @GetMapping("/week")
    public ResponseEntity<MassSchedule> weekMasses(@CookieValue(value = "cityId", required = false) String cityId,
                                                   @DateTimeFormat(pattern = "dd-MM-yyyy")
                                                   @RequestParam(value = "date", required = false) LocalDate day,
                                                   @RequestParam(value = "parishId", required = false) String parishId,
                                                   @RequestParam(value = "online", defaultValue = "false") boolean online,
                                                   @RequestParam(value = "rorate", defaultValue = "false") boolean rorate,
                                                   @RequestHeader(name = "x-show-pending", required = false, defaultValue = "false") boolean showPending) {

        LocalDate startDate = day == null ? dateTimeProvider.today() : day;
        if (StringUtils.isEmpty(parishId)) {
            cityId = defaultCityService.getCityIdOrDefault(cityId);
        }
        return ResponseEntity.ok(deprecatedMassService.weekMasses(
                cityId, parishId, startDate, online, rorate, showPending));
    }

    @GetMapping("/admin/week")
    @PreAuthorize("hasAnyRole('ADMIN', 'VOLUNTEER')")
    @Operation(description = "Расписание одного прихода с языком каждой Мессы для администраторов и волонтёров.")
    public ResponseEntity<MassSchedule> adminWeek(@RequestParam("parishId") String parishId,
                                                   @DateTimeFormat(pattern = "dd-MM-yyyy")
                                                   @RequestParam("date") LocalDate date) {
        if (StringUtils.isBlank(parishId)) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(massWeekService.adminWeek(parishId, date));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public void propagateAccessDenied(AccessDeniedException exception) {
        // Let Spring Security return 403 before the legacy MVC handler turns the denial into 500.
        throw exception;
    }

    @GetMapping
    public ResponseEntity<List<DeprecatedMass>> filterMasses(
            @RequestParam("filter") String filter,
            @RequestParam(value = "offset", required = false, defaultValue = "0") Integer page,
            @RequestParam(value = "limit", required = false, defaultValue = "10") Integer perPage,
            @RequestParam(value = "sort", required = false, defaultValue = "+name") String sorting) {
        return ResponseEntity.ok(
                deprecatedMassService.search(filter, page, perPage, sorting)
        );
    }

    /**
     * Расписание месс для парафии по ее API-ключу из параметра запроса
     *
     * @param paramsApiKey ключ парафии из параметра запроса (отличает этот эндпоинт от
     *                     {@link MassController#weekMasses} )
     */
    @Deprecated
    @Operation(hidden = true)
    @GetMapping(value = "/parish-week", params = "apiKey")
    public ResponseEntity<List<MassDay>> scheduleByParishKeyFromParams(@RequestParam(value = "apiKey") final String paramsApiKey) {
        return privateParishScheduleByApiKey(paramsApiKey);
    }

    /**
     * Расписание месс для парафии по ее API-ключу из заголовка запроса
     *
     * @param apiKey ключ парафии из заголовка запроса (отличает этот эндпоинт от
     *               {@link MassController#weekMasses} )
     */
    @Operation(description = "Возвращает расписание парафии по ключу из заголовка parish-week-api-key.",
            parameters = @Parameter(name = "apiKey", in = ParameterIn.QUERY, deprecated = true,
                    description = "Использование query-параметра apiKey в приложениях не найдено, поэтому поддержка этого параметра в v2 не предусмотрена."))
    @GetMapping(value = "/parish-week", headers = "parish-week-api-key")
    public ResponseEntity<List<MassDay>> scheduleByParishKeyFromHeaders(@RequestHeader(value = "parish-week-api-key") final String apiKey) {
        return privateParishScheduleByApiKey(apiKey);
    }

    /**
     * Расписание месс для парафии по api-ключу
     *
     * @param apiKey API-ключ парафии (соответсвует ключу одной из парафий)
     */
    private ResponseEntity<List<MassDay>> privateParishScheduleByApiKey(final String apiKey) {

        final String parishKey = Optional.ofNullable(apiKey)
                .map(imshaProperties.getParishWeekApiKeys().getMap()::get)
                .orElseThrow(ResourceNotFoundException::new);
        final Parish parish = parishService.findParishByKey(parishKey)
                .orElseThrow(ResourceNotFoundException::new);
        return ResponseEntity.ok(deprecatedMassService.parishWeek(parish.getId(), dateTimeProvider.today()));
    }
}
