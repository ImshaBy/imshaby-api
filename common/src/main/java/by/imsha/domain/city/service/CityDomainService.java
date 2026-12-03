package by.imsha.domain.city.service;


import by.imsha.infrastructure.persistence.city.entity.City;
import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.infrastructure.persistence.city.service.CityPersistenceService;
import by.imsha.infrastructure.persistence.parish.service.ParishPersistenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.Optional;
import java.util.Set;


@Service
@Slf4j
@RequiredArgsConstructor
@Validated
public class CityDomainService {

    private final CityPersistenceService cityPersistence;
    private final ParishPersistenceService parishPersistence;

    public City createCity(final @Valid City city) {
        return cityPersistence.save(city);
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = "cityCache", key = "#p0"),
            @CacheEvict(cacheNames = "pendingParishes", key = "'parishCity:' + #p0"),
            @CacheEvict(cacheNames = "citiesWithParishCache", allEntries = true)
    })
    public void removeCity(String id) {
        cityPersistence.deleteById(id);
    }

    @CacheEvict(cacheNames = "cityCache", key = "#p0.id", condition = "#result != null")
    public City updateCity(City city) {
        return cityPersistence.save(city);
    }


    @Cacheable(cacheNames = "cityCache")
    public Optional<City> retrieveCity(String id) {
        return retrieveCityForUpdate(id);
    }

    public City findByKey(String key) {
        return cityPersistence.findByKey(key);
    }

    public Optional<City> retrieveCityForUpdate(String id) {
        return cityPersistence.findById(id);
    }

    public Page<City> getAllCities(Integer page, Integer size) {
        return cityPersistence.findAll(page, size);
    }

    @Cacheable(cacheNames = "cityCache", key = "'allCities'", unless = "#result != null")
    public List<City> getAllCities() {
        return cityPersistence.findAll();
    }

    @Cacheable(cacheNames = "citiesWithParishCache")
    public Set<String> getCityWithApprovedParishesIds() {
        return parishPersistence.findCityIdsByParishState(Parish.State.APPROVED);
    }
}
