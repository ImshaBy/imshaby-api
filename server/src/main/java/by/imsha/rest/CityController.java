package by.imsha.rest;

import by.imsha.infrastructure.persistence.city.entity.City;
import by.imsha.domain.dto.CityInfo;
import by.imsha.domain.dto.LocalizedCityInfo;
import by.imsha.domain.dto.UpdateEntityInfo;
import by.imsha.utils.Constants;
import by.imsha.validation.common.AvailableLocale;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import java.util.Enumeration;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import by.imsha.features.city.management.service.CityManagementService;

/*
 * Demonstrates how to set up RESTful API endpoints using Spring MVC
 */

@RestController
@RequestMapping(value = "/api/cities")
@Slf4j
@Validated
public class CityController {

    @Autowired
    private CityManagementService managementService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<City> createCity(@RequestBody CityInfo city) {
        return ResponseEntity.status(HttpStatus.CREATED).body(managementService.createCity(city));
    }

    @PutMapping("/{cityId}/lang/{locale}")
    public ResponseEntity<UpdateEntityInfo> createLocalizedCity(final @Valid @RequestBody LocalizedCityInfo cityInfo,
                                                                final @PathVariable("cityId") String id,
                                                                final @AvailableLocale(field = "locale", message = "CITY.002")
                                                                @PathVariable("locale") Locale locale) {
        return ResponseEntity.ok(managementService.createLocalizedCity(cityInfo, id, locale));
    }

    @GetMapping
    public ResponseEntity<Page<City>> getAllCity(
            final @Min(0) @RequestParam(value = "page", defaultValue = Constants.DEFAULT_PAGE_NUM) int page,
            final @Min(1) @RequestParam(value = "size", defaultValue = Constants.DEFAULT_PAGE_SIZE) int size,
            final HttpServletRequest request) {
        logHeaders(request);
        return ResponseEntity.ok(managementService.getAllCity(page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<City> getCity(final @PathVariable("id") String id) {
        return ResponseEntity.ok(managementService.getCity(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UpdateEntityInfo> updateCity(final @PathVariable("id") String id, final @RequestBody CityInfo cityInfo) {
        return ResponseEntity.ok(managementService.updateCity(id, cityInfo));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<UpdateEntityInfo> deleteCity(final @PathVariable("id") String id) {
        return ResponseEntity.ok(managementService.deleteCity(id));
    }

    //TODO выяснить для чего, и отрефакторить
    @Deprecated
    private void logHeaders(HttpServletRequest request) {
        if (!log.isWarnEnabled()) {
            return;
        }

        final List<String> headerAndValuesList = new LinkedList<>();
        final Enumeration<String> headerNames = request.getHeaderNames();

        while (headerNames.hasMoreElements()) {
            final String headerName = headerNames.nextElement();
            final Enumeration<String> headerValues = request.getHeaders(headerName);
            final List<String> values = new LinkedList<>();

            while (headerValues.hasMoreElements()) {
                values.add(headerValues.nextElement());
            }

            headerAndValuesList.add(
                    String.format("%s = [%s]", headerName, String.join(", ", values))
            );
        }

        log.warn(request.getRequestURI() + " headers: " + String.join("; ", headerAndValuesList));
    }
}
