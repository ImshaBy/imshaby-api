package by.imsha.features.mass.week;

import by.imsha.domain.dto.MassNav;
import by.imsha.domain.dto.MassSchedule;
import by.imsha.meilisearch.model.SearchResultItem;
import by.imsha.meilisearch.reader.MassSearchFilter;
import by.imsha.meilisearch.reader.MeilisearchReader;
import by.imsha.meilisearch.reader.SearchResult;
import by.imsha.features.city.selection.DefaultCityService;
import by.imsha.service.DeprecatedScheduleFactory;
import by.imsha.utils.DateTimeProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class IndexedMassWeekService {
    private static final ZoneOffset BEL_ZONE_OFFSET = ZoneOffset.ofHours(3);

    private final DateTimeProvider dateTimeProvider;
    private final DefaultCityService defaultCityService;
    private final MeilisearchReader meilisearchReader;
    private final DeprecatedScheduleFactory scheduleFactory;
    private final MassWeekService massWeekService;

    public MassSchedule search(String cityId, LocalDate date, String parishId, boolean onlineOnly,
                               boolean rorateOnly, String massLang) {
        final LocalDate dateFrom = Optional.ofNullable(date).orElseGet(dateTimeProvider::today);
        //за 7 дней (неделю), включая дату dateFrom
        final LocalDate dateTo = dateFrom.plusDays(6);
        final Boolean rorate = rorateOnly ? true : null;
        final Boolean online = onlineOnly ? true : null;
        cityId = defaultCityService.getCityIdOrDefault(cityId);

        final SearchResult searchResult = meilisearchReader.searchAllMasses(MassSearchFilter.builder()
                .dateTimeFrom(LocalDateTime.of(dateFrom, LocalTime.MIN).atOffset(BEL_ZONE_OFFSET))
                .dateTimeTo(LocalDateTime.of(dateTo, LocalTime.MAX).atOffset(BEL_ZONE_OFFSET))
                .cityId(cityId)
                .parishId(parishId)
                .lang(massLang)
                .rorate(rorate)
                .online(online)
                .build());

        final List<SearchResultItem> resultItems = searchResult.hits();
        final Map<String, Map<String, Integer>> facetDistribution = searchResult.facetDistribution();

        final MassSchedule massSchedule = scheduleFactory.build(dateFrom, resultItems);

        massSchedule.createSchedule();

        final MassNav massNav = massWeekService.buildMassNavigationByFacetDistribution(cityId, parishId, onlineOnly,
                massLang, rorateOnly, facetDistribution);

        massSchedule.setNav(massNav);

        return massSchedule;
    }
}
