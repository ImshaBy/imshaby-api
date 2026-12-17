package by.imsha.service;

import by.imsha.domain.parish.service.ParishDomainService;

import by.imsha.domain.city.service.CityDomainService;

import by.imsha.domain.mass.schedule.MassCalendarMapper;

import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.domain.dto.CityName;
import by.imsha.domain.dto.MassInfo;
import by.imsha.domain.dto.MassParishInfo;
import by.imsha.domain.dto.MassSchedule;
import by.imsha.domain.dto.mapper.CityNameMapper;
import by.imsha.domain.dto.mapper.DeprecatedMassMapper;
import by.imsha.domain.dto.mapper.MassInfoMapper;
import by.imsha.domain.dto.mapper.MassParishInfoMapper;
import by.imsha.meilisearch.model.SearchResultItem;
import by.imsha.utils.ServiceUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * @author Alena Misan
 * TODO refactor process of schedule initialization
 */
@Service
public class DeprecatedScheduleFactory {
    @Autowired
    private MassCalendarMapper massCalendarMapper;


    protected final Logger log = LoggerFactory.getLogger(this.getClass());

    @Autowired
    private MassParishInfoMapper massParishInfoMapper;
    @Autowired
    private MassInfoMapper massInfoMapper;
    @Autowired
    private DeprecatedMassMapper deprecatedMassMapper;
    @Autowired
    private ParishDomainService parishService;
    @Autowired
    CityNameMapper cityNameMapper;
    @Autowired
    CityDomainService cityService;

    public MassSchedule build(List<Mass> masses, LocalDate startDate, LocalDate endDate) {
        return build(masses, startDate, endDate, massInfoMapper::toMassInfo);
    }

    public MassSchedule buildAdminWeek(List<Mass> masses, LocalDate startDate) {
        return build(masses, startDate, startDate.plusDays(7), massInfoMapper::toAdminMassInfo);
    }

    private MassSchedule build(List<Mass> masses, LocalDate startDate, LocalDate endDate,
                               Function<Mass, MassInfo> toInfo) {
        MassSchedule schedule = new MassSchedule(startDate, massInfoMapper);
        for (Mass mass : masses) {
            if (mass.isDeleted()) {
                continue;
            }
            if (mass.getParishId() == null) {
                log.error(String.format("Mass with ID: %s is configured incorrectly - parish ID can not be null!", mass.getId()));
                continue;
            }else if(parishService.getParish(mass.getParishId()) == null){
                log.error(String.format("Mass with ID: %s is configured incorrectly - not existing parish is configured : %s!", mass.getId(), mass.getParishId()));
                continue;
            }
            var rule = massCalendarMapper.toScheduleRule(mass.getCalendar());
            var occurrences = rule.occurrences(startDate, endDate, ServiceUtils.BEL_ZONE_ID).toList();
            if (!occurrences.isEmpty()) {
                MassInfo info = toInfo.apply(mass);
                if (!rule.monthly()) {
                    var legacy = deprecatedMassMapper.toDeprecatedMass(mass);
                    info.setDays(legacy.getDays());
                    info.setStartDate(legacy.getStartDate());
                    info.setEndDate(legacy.getEndDate());
                }
                occurrences.forEach(occurrence -> schedule.populateOccurrence(info, occurrence));
            }
        }
        return schedule;
    }


    /**
     * Build schedule based on week-day, filters masses that is configured not in week from provided startWeekDay
     *
     * */
    public MassSchedule build(List<Mass> masses, LocalDate startDate) {
        LocalDate endDate = LocalDate.of(startDate.getYear(), startDate.getMonth(), startDate.getDayOfMonth()).plusDays(7);
        return build(masses, startDate, endDate);

    }

    public MassSchedule build(final LocalDate dateFrom, final List<SearchResultItem> resultItems) {
        final MassSchedule massSchedule = new MassSchedule(dateFrom, massInfoMapper, true);

        final Map<String, MassParishInfo> parishInfoCache = new HashMap<>();
        final Map<String, CityName> cityNameCache = new HashMap<>();

        resultItems.forEach(resultItem -> {
            final DayOfWeek dayOfWeek = resultItem.dateTime().getDayOfWeek();

            final MassInfo massInfo = new MassInfo();
            massInfo.setId(resultItem.massId());
            massInfo.setCity(
                    cityNameCache.computeIfAbsent(
                            resultItem.city().id(),
                            cityId -> cityService.retrieveCity(cityId)
                                    .map(cityNameMapper::mapToCityName)
                                    .orElse(null)
                    )
            );
            massInfo.setParish(
                    parishInfoCache.computeIfAbsent(
                            resultItem.parish().id(),
                            parishId -> parishService.getParish(parishId)
                                    .map(massParishInfoMapper::toMassParishInfo)
                                    .orElse(null))
            );
            massInfo.setDuration(resultItem.duration());
            massInfo.setInfo(resultItem.notes());
            massInfo.setDays(new int[]{dayOfWeek.getValue()});//берем день недели из текущей date
            massInfo.setOnline(resultItem.online());
            massInfo.setRorate(resultItem.rorate());
            massInfo.setLastModifiedDate(resultItem.lastModifiedDate());

            massSchedule.populateContainers(massInfo, dayOfWeek, resultItem.dateTime().toLocalTime());
        });

        return massSchedule;
    }
}
