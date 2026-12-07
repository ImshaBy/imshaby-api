package by.imsha.domain.mass.service;

import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.exception.ResourceNotFoundException;
import by.imsha.infrastructure.persistence.mass.service.MassPersistenceService;
import by.imsha.mass.scheduling.application.ScheduleConflict;
import by.imsha.domain.mass.schedule.MassCalendarMapper;
import by.imsha.validation.mass.MassGroups;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@Validated
@RequiredArgsConstructor
@Slf4j
public class MassDomainService {
    private final MassPersistenceService persistence;
    private final MassCalendarMapper massCalendarMapper;

    @Caching(evict = {
            @CacheEvict(cacheNames = "massCache", key = "'massesByCity:' + #p0.cityId"),
            @CacheEvict(cacheNames = "massCache", key = "'massesByParish:' + #p0.parishId")
    })
    @Validated(MassGroups.ScheduleWrite.class)
    public Mass create(@Valid Mass mass) {
        return persistence.insert(mass);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "massCache", key = "#p0.id"),
            @CacheEvict(cacheNames = "massCache", key = "'massesByCity:' + #p0.cityId"),
            @CacheEvict(cacheNames = "massCache", key = "'massesByParish:' + #p0.parishId")
    })
    @Validated(MassGroups.ScheduleWrite.class)
    public synchronized Mass updateMass(@Valid Mass mass) {
        if (!persistence.existsById(mass.getId())) {
            throw new ResourceNotFoundException("resource not found");
        }
        return persistence.save(mass);
    }

    @Cacheable(cacheNames = "massCache")
    public Optional<Mass> getMass(String id) {
        return persistence.findById(id);
    }

    public Mass requireMassForUpdate(String id) {
        return persistence.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("resource not found"));
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "massCache", key = "#p0.id"),
            @CacheEvict(cacheNames = "massCache", key = "'massesByCity:' + #p0.cityId"),
            @CacheEvict(cacheNames = "massCache", key = "'massesByParish:' + #p0.parishId")
    })
    public synchronized void deleteMass(Mass mass) {
        persistence.delete(mass);
    }

    public Mass getRequiredActive(String id) {
        return persistence.findById(id)
                .filter(mass -> !mass.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("resource not found"));
    }

    @CacheEvict(cacheNames = "massCache", allEntries = true)
    public void cancelOccurrence(String id, Instant start) {
        Mass mass = getRequiredActive(id);
        var calendar = mass.getCalendar();
        if (!massCalendarMapper.toScheduleRule(calendar).contains(start)
                || !persistence.addExdate(id, calendar, start)) {
            throw new ResourceNotFoundException("mass occurrence not found");
        }
    }

    @CacheEvict(cacheNames = "massCache", allEntries = true)
    public synchronized void cancelSeries(String id) {
        if (!persistence.markDeletedIfActive(id)) {
            throw new ResourceNotFoundException("resource not found");
        }
    }

    @Cacheable(cacheNames = "massCache", key = "'massesByParish:' + #parishId")
    public List<Mass> findAllByParishId(String parishId) {
        var masses = persistence.findAllByParishId(parishId);
        if (masses.isEmpty()) {
            log.warn("No masses found with parish id = {}", parishId);
        }
        return masses;
    }

    public List<Mass> findActiveByParishId(String parishId) {
        return persistence.findActiveByParishId(parishId);
    }

    @Cacheable(cacheNames = "massCache", key = "'massesByCity:' + #cityId")
    public List<Mass> findActiveByCityId(String cityId) {
        var masses = persistence.findActiveByCityId(cityId);
        if (masses.isEmpty()) {
            log.warn("No masses found with city id = {}, and deleted = false", cityId);
        }
        return masses;
    }

    public List<Mass> search(String filter, int offset, int limit, String sort) {
        if (StringUtils.isBlank(filter)) {
            log.info("No searching masses: query is blank");
            return null;
        }
        return persistence.search(filter, offset, limit, sort);
    }

    public Optional<Mass> findScheduleConflict(Mass mass) {
        if (mass.isDeleted()) {
            return Optional.empty();
        }
        var rule = massCalendarMapper.toScheduleRule(mass.getCalendar());
        return findActiveByParishId(mass.getParishId()).stream()
                .filter(other -> !Objects.equals(mass.getId(), other.getId()))
                .filter(other -> ScheduleConflict.intersects(rule, massCalendarMapper.toScheduleRule(other.getCalendar())))
                .findFirst();
    }
}
