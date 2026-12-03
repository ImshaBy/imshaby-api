package by.imsha.infrastructure.persistence.city.service;

import by.imsha.infrastructure.persistence.city.entity.City;
import by.imsha.infrastructure.persistence.city.repository.CityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CityPersistenceService {
    private final CityRepository cities;

    public City save(City city) {
        return cities.save(city);
    }

    public void deleteById(String id) {
        cities.deleteById(id);
    }

    public Optional<City> findById(String id) {
        return cities.findById(id);
    }

    public Page<City> findAll(int page, int size) {
        return cities.findAll(PageRequest.of(page, size));
    }

    public City findByKey(String key) {
        return cities.findByKey(key);
    }

    public List<City> findAll() {
        return cities.findAll();
    }
}
