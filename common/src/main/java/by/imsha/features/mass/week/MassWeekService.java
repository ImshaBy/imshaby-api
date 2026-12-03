package by.imsha.features.mass.week;

import by.imsha.infrastructure.persistence.city.entity.City;
import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.domain.dto.MassDay;
import by.imsha.domain.dto.MassFilterType;
import by.imsha.domain.dto.MassFilterValue;
import by.imsha.domain.dto.MassInfo;
import by.imsha.domain.dto.MassNav;
import by.imsha.domain.dto.MassSchedule;
import by.imsha.domain.mass.service.MassDomainService;
import by.imsha.meilisearch.model.SearchRecord;
import by.imsha.domain.city.service.CityDomainService;
import by.imsha.service.DeprecatedScheduleFactory;
import by.imsha.domain.parish.service.ParishDomainService;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.text.Collator;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static by.imsha.utils.LocalizedUtils.getLocalizedCityName;
import static by.imsha.utils.LocalizedUtils.getLocalizedParishName;
import static by.imsha.utils.LocalizedUtils.getLocalizedParishShortName;
import static by.imsha.utils.UserLocaleHolder.getUserLocale;

@Service
@RequiredArgsConstructor
public class MassWeekService {
    /**
     * Мап, для кэширования компараторов для различных локалей
     */
    private static final Map<String, Comparator<MassFilterValue>> COMPARATOR_CACHE = new HashMap<>();

    private final CityDomainService cityService;

    private final ParishDomainService parishService;

    private final DeprecatedScheduleFactory scheduleFactory;

    private final MassDomainService massDomainService;

    private List<Mass> filterOutOnlyOnline(List<Mass> masses) {
        return masses.stream().filter(mass -> BooleanUtils.toBoolean(mass.getOnline()))
                .collect(Collectors.toList());
    }

    private List<Mass> filterByMassLang(List<Mass> masses, String massLang) {
        return masses.stream().filter(mass -> StringUtils.equals(mass.getLangCode(), massLang))
                .collect(Collectors.toList());
    }

    private List<Mass> filterOutRorateOnly(List<Mass> masses) {
        return masses.stream().filter(mass -> BooleanUtils.isTrue(mass.getRorate()))
                .collect(Collectors.toList());
    }

    public List<MassDay> parishWeek(String parishId, LocalDate startDate) {
        MassSchedule schedule = scheduleFactory.build(massDomainService.findActiveByParishId(parishId), startDate);
        schedule.createSchedule();
        return schedule.getSchedule();
    }

    public MassSchedule weekMasses(String cityId, String parishId, LocalDate startDate,
                                   boolean online, boolean rorate, String massLang, boolean showPending) {
        List<Mass> masses;
        if (StringUtils.isNotEmpty(parishId)) {
            var parish = parishService.getParish(parishId)
                    .filter(value -> showPending || value.getState() == Parish.State.APPROVED);
            if (parish.isPresent()) {
                cityId = parish.get().getCityId();
                masses = massDomainService.findActiveByParishId(parishId);
            } else {
                masses = List.of();
            }
        } else {
            masses = massDomainService.findActiveByCityId(cityId);
            if (!showPending) {
                var notApproved = parishService.getNotApprovedParishIds(cityId);
                masses = masses.stream().filter(mass -> !notApproved.contains(mass.getParishId())).toList();
            }
        }
        if (online) {
            masses = filterOutOnlyOnline(masses);
        }
        if (StringUtils.isNotEmpty(massLang)) {
            masses = filterByMassLang(masses, massLang);
        }
        if (rorate) {
            masses = filterOutRorateOnly(masses);
        }

        MassSchedule schedule = scheduleFactory.build(masses, startDate);
        schedule.createSchedule();
        schedule.setNav(buildMassNavigation(schedule, cityId, parishId,
                Boolean.toString(online), massLang, rorate));
        return schedule;
    }

    public MassNav buildMassNavigationByFacetDistribution(final String cityId, final String parishId,
                                                                                   final boolean online, final String massLang,
                                                                                   final boolean rorate,
                                                          final Map<String, Map<String, Integer>> facetDistribution) {
        //--- Построение selected на основании переданных фильтров
        final TreeMap<String, MassFilterValue> selectedValuesMap = new TreeMap<>();

        if (StringUtils.isNotEmpty(cityId)) {
            selectedValuesMap.put(MassFilterType.CITY.getName(), MassFilterValue.builder().type(MassFilterType.CITY)
                    .name(MassFilterType.CITY.getName()).value(cityId).build());
        }
        if (StringUtils.isNotEmpty(parishId)) {
            selectedValuesMap.put(MassFilterType.PARISH.getName(), MassFilterValue.builder().type(MassFilterType.PARISH)
                    .name(MassFilterType.PARISH.getName()).value(parishId).build());
        }
        selectedValuesMap.put(MassFilterType.ONLINE.getName(), MassFilterValue.builder().type(MassFilterType.ONLINE)
                .name(MassFilterType.ONLINE.getName()).value(Boolean.toString(online)).build());
        if (StringUtils.isNotEmpty(massLang)) {
            selectedValuesMap.put(MassFilterType.LANG.getName(), MassFilterValue.builder().type(MassFilterType.LANG)
                    .name(MassFilterType.LANG.getName()).value(massLang).build());
        }
        if (rorate) {
            selectedValuesMap.put(MassFilterType.RORATE.getName(), MassFilterValue.builder().type(MassFilterType.RORATE)
                    .name(MassFilterType.RORATE.getName()).value(String.valueOf(rorate)).build());
        }

        //--- Построение guided на основании полученных из индекса facet distribution
        // FIXME и запросов(кэшированных) , тут можно заменить на запросы (2 запроса) facet distribution
        //  по городам (1) и парафиям города (2)
        final Set<MassFilterValue> massFilterValues = new HashSet<>();

        facetDistribution.getOrDefault(SearchRecord.FilterableAttribute.ONLINE, Collections.emptyMap())
                .keySet()
                .forEach(value ->
                        massFilterValues.add(MassFilterValue.builder()
                                .type(MassFilterType.ONLINE)
                                .name(value)
                                .value(value)
                                .build())
                );

        facetDistribution.getOrDefault(SearchRecord.FilterableAttribute.LANG, Collections.emptyMap())
                .keySet()
                .forEach(value ->
                        massFilterValues.add(MassFilterValue.builder()
                                .type(MassFilterType.LANG)
                                .name(value)
                                .value(value)
                                .build())
                );

        facetDistribution.getOrDefault(SearchRecord.FilterableAttribute.RORATE, Collections.emptyMap())
                .keySet()
                .forEach(value ->
                        massFilterValues.add(MassFilterValue.builder()
                                .type(MassFilterType.RORATE)
                                .name(value)
                                .value(value)
                                .build())
                );

        //TODO здесь не facet`ы , а отдельный запрос
        //всегда должны быть доступны все парафии выбранного города (а не только одна выбранная)
        final List<MassFilterValue> parishMassFilterValues = getAllApprovedParishesByCityAsMassFilterValues(cityId);
        massFilterValues.addAll(parishMassFilterValues);

        // TODO to consider contry or other region (no need to return all cities in the system)

        List<City> cities = cityService.getAllCities();
        Set<String> cityWithApprovedParishesIds = cityService.getCityWithApprovedParishesIds();

        final String locale = getUserLocale().orElse(null);

        //TODO здесь не facet`ы , а отдельный запрос
        List<MassFilterValue> cityFilterValues = cities.stream()
                .filter(city -> cityWithApprovedParishesIds.contains(city.getId()))
                .map(city -> MassFilterValue.builder()
                        .name(getLocalizedCityName(city, locale))
                        .value(city.getId())
                        .type(MassFilterType.CITY)
                        .build())
                .toList();
        massFilterValues.addAll(cityFilterValues);

        //сортируем значения на основании локали пользователя
        final Comparator<MassFilterValue> comparator = COMPARATOR_CACHE.computeIfAbsent(locale, key -> {
            final Collator collator = Collator.getInstance(new Locale(key));
            return (first, second) -> collator.compare(first.getName().toLowerCase(), second.getName().toLowerCase());
        });

        final TreeMap<String, Set<MassFilterValue>> guidedValuesMap = massFilterValues.stream().collect(
                Collectors.groupingBy(
                        massFilterValue -> massFilterValue.getType().getName(),
                        TreeMap::new,
                        Collectors.toCollection(() -> new TreeSet<>(comparator))
                )
        );

        return new MassNav(selectedValuesMap, guidedValuesMap);
    }

    private MassNav buildMassNavigation(MassSchedule massSchedule, String cityId,
                                       String parishId, String online, String massLang,
                                       boolean rorate){

        MassNav nav = new MassNav();
        Collection<Map<LocalTime, List<MassInfo>>> massInfosByTime = massSchedule.getMassesByDay().values();

        Set<MassFilterValue> massFilterValues =  massInfosByTime.stream()
                .flatMap(x -> x.values().stream())
                .flatMap(y -> y.stream())
                .map(massInfo -> {
                    //значения флага online определяются только на основе парафий, попавших в выборку
                    // (а выборка, как минимум, по городу есть всегда)
                    MassFilterValue onlineFilterValue = MassFilterValue.builder()
                            .type(MassFilterType.ONLINE)
                            .name(String.valueOf(massInfo.isOnline()))
                            .value(String.valueOf(massInfo.isOnline()))
                            .build();
                    //значения lang определяются только на основе парафий, попавших в выборку
                    // (а выборка, как минимум, по городу есть всегда)
                    MassFilterValue langFilterValue = MassFilterValue.builder()
                            .type(MassFilterType.LANG)
                            .name(massInfo.getLangCode())
                            .value(massInfo.getLangCode())
                            .build();
                    //значения rorate определяются только на основе парафий, попавших в выборку
                    // (а выборка, как минимум, по городу есть всегда)
                    MassFilterValue rorateFilterValue = MassFilterValue.builder()
                            .type(MassFilterType.RORATE)
                            .name(String.valueOf(massInfo.isRorate()))
                            .value(String.valueOf(massInfo.isRorate()))
                            .build();
                    return  Arrays.asList(onlineFilterValue, langFilterValue, rorateFilterValue);
                })
                .flatMap(filterValues -> filterValues.stream())
                .collect(Collectors.toSet());

        //всегда должны быть доступны все парафии выбранного города (а не только одна выбранная)
        final List<MassFilterValue> parishMassFilterValues = getAllApprovedParishesByCityAsMassFilterValues(cityId);
        massFilterValues.addAll(parishMassFilterValues);

            // TODO to consider contry or other region (no need to return all cities in the system)

        List<City> cities = cityService.getAllCities();
        Set<String> cityWithApprovedParishesIds = cityService.getCityWithApprovedParishesIds();

        final String locale = getUserLocale().orElse(null);

        List<MassFilterValue> cityFilterValues = cities.stream()
                .filter(city -> cityWithApprovedParishesIds.contains(city.getId()))
                .map(city -> MassFilterValue.builder()
                        .name(getLocalizedCityName(city, locale))
                        .value(city.getId())
                        .type(MassFilterType.CITY)
                        .build())
                .collect(Collectors.toList());
        massFilterValues.addAll(cityFilterValues);

        //сортируем значения на основании локали пользователя
        final Comparator<MassFilterValue> comparator = COMPARATOR_CACHE.computeIfAbsent(locale, key -> {
            final Collator collator = Collator.getInstance(new Locale(key));
            return (first, second) -> collator.compare(first.getName().toLowerCase(), second.getName().toLowerCase());
        });

        final TreeMap<String, Set<MassFilterValue>> guidedMap = massFilterValues.stream().collect(
                Collectors.groupingBy(
                        massFilterValue -> massFilterValue.getType().getName(),
                        TreeMap::new,
                        Collectors.toCollection(() -> new TreeSet<>(comparator))
                )
        );
        nav.setGuided(guidedMap);
        TreeMap<String, MassFilterValue> selectedMap = new TreeMap<>();
        if(StringUtils.isNotEmpty(cityId)){
            selectedMap.put(MassFilterType.CITY.getName(), MassFilterValue.builder().type(MassFilterType.CITY)
                .name(MassFilterType.CITY.getName()).value(cityId).build());
        }
        if(StringUtils.isNotEmpty(parishId)){
            selectedMap.put(MassFilterType.PARISH.getName(), MassFilterValue.builder().type(MassFilterType.PARISH)
                .name(MassFilterType.PARISH.getName()).value(parishId).build());
        }
        if(StringUtils.isNotEmpty(online)){
            selectedMap.put(MassFilterType.ONLINE.getName(), MassFilterValue.builder().type(MassFilterType.ONLINE)
                .name(MassFilterType.ONLINE.getName()).value(online).build());
        }
        if(StringUtils.isNotEmpty(massLang)){
            selectedMap.put(MassFilterType.LANG.getName(), MassFilterValue.builder().type(MassFilterType.LANG)
                .name(MassFilterType.LANG.getName()).value(massLang).build());
        }
        if(rorate){
            selectedMap.put(MassFilterType.RORATE.getName(), MassFilterValue.builder().type(MassFilterType.RORATE)
                    .name(MassFilterType.RORATE.getName()).value(String.valueOf(rorate)).build());
        }
        nav.setSelected(selectedMap);
        return nav;
    }

    /**
     * Получить все подтвержденные парафии города в виде {@link MassFilterValue}
     */
    private List<MassFilterValue> getAllApprovedParishesByCityAsMassFilterValues(final String cityId) {
        final String locale = getUserLocale().orElse(null);

        return parishService.findApprovedByCityId(cityId).stream()
                .map(parish -> MassFilterValue.builder()
                        .type(MassFilterType.PARISH)
                        .name(Optional.ofNullable(getLocalizedParishShortName(parish, locale))
                                .orElseGet(() -> getLocalizedParishName(parish, locale)))
                        .value(parish.getId())
                        .build())
                .collect(Collectors.toList());
    }
}
