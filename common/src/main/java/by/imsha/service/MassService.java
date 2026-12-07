package by.imsha.service;

import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.domain.dto.MassDay;
import by.imsha.domain.dto.MassSchedule;
import by.imsha.domain.mass.service.MassDomainService;
import by.imsha.features.mass.week.MassWeekService;
import by.imsha.mass.scheduling.domain.CalendarSchedule;
import by.imsha.domain.mass.schedule.MassCalendarMapper;
import by.imsha.infrastructure.persistence.mass.service.MassPersistenceService;
import org.apache.commons.lang3.tuple.Triple;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * @author Alena Misan
 */

@Service
public class MassService {
    @Autowired
    private MassCalendarMapper massCalendarMapper;

    @Autowired
    private MassPersistenceService massPersistenceService;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private MassDomainService massDomainService;

    @Autowired
    private MassWeekService massWeekService;

    public Mass createMass(Mass mass) {
        return massDomainService.create(mass);
    }

    public Optional<Mass> getMass(String id) {
        return massDomainService.getMass(id);
    }

    public Mass requireMassForUpdate(String id) {
        return massDomainService.requireMassForUpdate(id);
    }

    public List<Mass> search(String filter, int offset, int limit, String sort) {
        return massDomainService.search(filter, offset, limit, sort);
    }

    public synchronized Mass updateMass(Mass mass) {
        return massDomainService.updateMass(mass);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "massCache", key = "#p0"),
            @CacheEvict(cacheNames = "massCache", key = "'massesByCity:' + #result.cityId"),
            @CacheEvict(cacheNames = "massCache", key = "'massesByParish:' + #result.parishId")
    })
    public synchronized Mass removeMass(String id) {
        Mass mass = requireMassForUpdate(id);
        massPersistenceService.delete(mass);
        return mass;
    }

    public synchronized Triple<String, String, String> removeMass(String id, Instant from, Instant toExclusive) {
        Mass baseMass = requireMassForUpdate(id);
        try {
            return removeMassInterval(baseMass, from, toExclusive);
        } finally {
            // A split can persist the first remainder before the second write fails.
            var cache = cacheManager.getCache("massCache");
            if (cache != null) {
                cache.evictIfPresent(baseMass.getId());
                cache.evictIfPresent("massesByCity:" + baseMass.getCityId());
                cache.evictIfPresent("massesByParish:" + baseMass.getParishId());
            }
        }
    }

    private Triple<String, String, String> removeMassInterval(Mass baseMass, Instant from, Instant toExclusive) {
        var rule = massCalendarMapper.toScheduleRule(baseMass.getCalendar());
        Instant start = rule.start().toInstant();
        Instant end = rule.until();
        if ((end != null && end.isBefore(from)) || (toExclusive != null && !start.isBefore(toExclusive))) {
            return Triple.of(null, null, null);
        }

        Instant nextStart = toExclusive == null ? null : rule.starts(toExclusive,
                toExclusive.plus(7, java.time.temporal.ChronoUnit.DAYS)).findFirst().orElse(null);
        var calendar = baseMass.getCalendar();
        String updatedId = null;
        if (start.isBefore(from)) {
            Instant cutoff = from.minusSeconds(1);
            var truncated = new CalendarSchedule(start, calendar.rrule(), ZoneId.of(calendar.timezone()),
                    calendar.exdates()).withUntil(cutoff);
            var exclusions = calendar.exdates().stream().filter(date -> !date.isAfter(cutoff)).toList();
            baseMass.setCalendar(new Mass.CalendarDescription(
                    truncated.dtstart(), truncated.rrule(), calendar.timezone(), exclusions));
            updatedId = massPersistenceService.save(baseMass).getId();
        }

        if (nextStart != null) {
            Mass remainder = updatedId == null ? baseMass : new Mass(baseMass);
            var exclusions = calendar.exdates().stream().filter(date -> !date.isBefore(nextStart)).toList();
            remainder.setCalendar(new Mass.CalendarDescription(nextStart, calendar.rrule(), calendar.timezone(), exclusions));
            String remainderId = massPersistenceService.save(remainder).getId();
            return updatedId == null ? Triple.of(remainderId, null, null) : Triple.of(updatedId, remainderId, null);
        }
        if (updatedId == null) {
            massPersistenceService.delete(baseMass);
            return Triple.of(null, null, baseMass.getId());
        }
        return Triple.of(updatedId, null, null);
    }


    @CacheEvict(cacheNames = "massCache", allEntries = true)
    public synchronized List<Mass> removeMasses(String parishId){
        return massPersistenceService.deleteByParishId(parishId);
    }

    public List<MassDay> parishWeek(String parishId, LocalDate startDate) {
        return massWeekService.parishWeek(parishId, startDate);
    }

    public MassSchedule weekMasses(String cityId, String parishId, LocalDate startDate,
                                  boolean online, boolean rorate, String massLang, boolean showPending) {
        return massWeekService.weekMasses(cityId, parishId, startDate, online, rorate, massLang, showPending);
    }

}
