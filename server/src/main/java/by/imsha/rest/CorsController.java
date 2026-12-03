package by.imsha.rest;

import by.imsha.infrastructure.persistence.cors.entity.Cors;
import by.imsha.domain.dto.CorsInfo;
import by.imsha.domain.dto.UpdateEntityInfo;
import by.imsha.utils.Constants;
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
import org.springframework.web.bind.annotation.RestController;
import by.imsha.features.cors.management.service.CorsManagementService;

@RestController
@RequestMapping(value = "/api/cors")
@Slf4j
@Validated
public class CorsController {

    @Autowired
    private CorsManagementService managementService;

    @PostMapping
    public ResponseEntity<Cors> createCors(@RequestBody CorsInfo corsInfo) {
        return ResponseEntity.status(HttpStatus.CREATED).body(managementService.createCors(corsInfo));
    }

    @GetMapping
    public ResponseEntity<Page<Cors>> getAllCors(
            final @RequestParam(value = "page", defaultValue = Constants.DEFAULT_PAGE_NUM) int page,
            final @RequestParam(value = "size", defaultValue = Constants.DEFAULT_PAGE_SIZE) int size) {
        return ResponseEntity.ok(managementService.getAllCors(page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Cors> getCors(final @PathVariable("id") String id) {
        return ResponseEntity.ok(managementService.getCors(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UpdateEntityInfo> updateCors(final @PathVariable("id") String id, final @RequestBody CorsInfo corsInfo) {
        return ResponseEntity.ok(managementService.updateCors(id, corsInfo));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<UpdateEntityInfo> deleteCors(final @PathVariable("id") String id) {
        return ResponseEntity.ok(managementService.deleteCors(id));
    }
}
