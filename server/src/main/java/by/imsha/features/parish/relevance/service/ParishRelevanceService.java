package by.imsha.features.parish.relevance.service;

import by.imsha.infrastructure.persistence.city.entity.City;
import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.domain.dto.ParishKeyUpdateInfo;
import by.imsha.domain.dto.UpdateEntitiesInfo;
import by.imsha.domain.dto.mapper.ParishKeyUpdateInfoMapper;
import by.imsha.exception.ResourceNotFoundException;
import by.imsha.infrastructure.persistence.parish.projection.ParishExpirationInfo;
import by.imsha.domain.city.service.CityDomainService;
import by.imsha.domain.mass.schedule.MassOccurrenceFactory;
import by.imsha.domain.mass.service.MassDomainService;
import by.imsha.domain.parish.service.ParishDomainService;
import by.imsha.utils.DateTimeProvider;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static by.imsha.utils.ServiceUtils.BEL_ZONE_ID;

@Service
@RequiredArgsConstructor
public class ParishRelevanceService {

    private final ParishDomainService parishService;
    private final MassDomainService masses;
    private final CityDomainService cityService;
    private final MassOccurrenceFactory occurrences;
    private final DateTimeProvider dateTimeProvider;
    private final ParishKeyUpdateInfoMapper parishKeyUpdateInfoMapper;

    public ParishExpirationInfo getParishExpirationInfo() {
        return this.parishService.getParishExpirationInfo();
    }

    public Set<ParishKeyUpdateInfo> retrieveParishKeysWithExpiredMasses(LocalDate date) {
        List<City> allCities = cityService.getAllCities();
        Set<String> allNotActiveParishes = allCities.stream()
                .map(city -> parishService.getNotApprovedParishIds(city.getId()))
                .flatMap(parishIds -> parishIds.stream())
                .collect(Collectors.toSet());

        LocalDate start = date == null ? dateTimeProvider.today() : date;
        Instant from = start.atStartOfDay(BEL_ZONE_ID).toInstant();
        Instant to = start.plusDays(7).atStartOfDay(BEL_ZONE_ID).toInstant();

        return allCities.stream()
                .flatMap(city -> masses.findActiveByCityId(city.getId()).stream())
                .filter(mass -> mass.getParishId() != null && !allNotActiveParishes.contains(mass.getParishId()))
                .filter(mass -> occurrences.occurrences(mass, from, to).findAny().isPresent())
                .map(Mass::getParishId)
                .distinct()
                .map(parishId -> parishService.getParish(parishId).orElseThrow())
                .filter(Parish::isNeedUpdate)
                .map(parishKeyUpdateInfoMapper::toParishKeyUpdateInfo)
                .collect(Collectors.toSet());
    }

    public UpdateEntitiesInfo confirmRelevance(String parishId) {
        Parish parish = parishService.getParishForUpdate(parishId).orElseThrow(ResourceNotFoundException::new);
        parish.setLastConfirmRelevance(dateTimeProvider.nowSystemDefaultZone());
        parishService.updateParish(parish);

        return new UpdateEntitiesInfo(Collections.singletonList(parish.getId()),
                UpdateEntitiesInfo.STATUS.UPDATED);
    }
}
