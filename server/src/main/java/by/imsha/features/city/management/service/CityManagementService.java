package by.imsha.features.city.management.service;

import by.imsha.infrastructure.persistence.city.entity.City;
import by.imsha.domain.LocalizedCity;
import by.imsha.domain.dto.CityInfo;
import by.imsha.domain.dto.LocalizedCityInfo;
import by.imsha.domain.dto.UpdateEntityInfo;
import by.imsha.domain.dto.mapper.CityMapper;
import by.imsha.exception.ResourceNotFoundException;
import by.imsha.domain.city.service.CityDomainService;
import org.springframework.data.domain.Page;
import java.util.HashMap;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CityManagementService {

    private final CityDomainService cityService;
    private final CityMapper cityMapper;

    public City createCity(CityInfo city) {
        return this.cityService.createCity(
                        City.builder()
                                .name(city.getName())
                                .key(city.getKey())
                                .build()
                );
    }

    public UpdateEntityInfo createLocalizedCity(LocalizedCityInfo cityInfo, String id, Locale locale) {
        final City city = this.cityService.retrieveCityForUpdate(id)
                .orElseThrow(ResourceNotFoundException::new);

        final LocalizedCity localizedCity = new LocalizedCity(locale.getLanguage(), id, cityInfo.getName());
        // hack to support backward compatibility
        if (city.getLocalizedInfo() == null) {
            city.setLocalizedInfo(new HashMap<>());
        }
        city.getLocalizedInfo().put(locale.getLanguage(), localizedCity);

        final City updatedCity = this.cityService.updateCity(city);

        return new UpdateEntityInfo(updatedCity.getId(), UpdateEntityInfo.STATUS.UPDATED);
    }

    public Page<City> getAllCity(int page, int size) {
        return this.cityService.getAllCities(page, size);
    }

    public City getCity(String id) {
        return this.cityService.retrieveCity(id)
                .orElseThrow(ResourceNotFoundException::new);
    }

    public UpdateEntityInfo updateCity(String id, CityInfo cityInfo) {
        final City city = this.cityService.retrieveCityForUpdate(id)
                .orElseThrow(ResourceNotFoundException::new);

        cityMapper.updateCityFromDTO(cityInfo, city);

        final City updatedCity = this.cityService.updateCity(city);

        return new UpdateEntityInfo(updatedCity.getId(), UpdateEntityInfo.STATUS.UPDATED);
    }

    public UpdateEntityInfo deleteCity(String id) {
        if (!this.cityService.retrieveCity(id).isPresent()) {
            throw new ResourceNotFoundException();
        }

        this.cityService.removeCity(id);

        return new UpdateEntityInfo(id, UpdateEntityInfo.STATUS.DELETED);
    }
}
