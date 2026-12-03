package by.imsha.features.city.management.v2.mapper;

import api_specification.by.imsha.server.city_management.v2.server.model.City;
import api_specification.by.imsha.server.city_management.v2.server.model.CityInfo;
import api_specification.by.imsha.server.city_management.v2.server.model.CityPage;
import api_specification.by.imsha.server.city_management.v2.server.model.CityPagePageable;
import api_specification.by.imsha.server.city_management.v2.server.model.UpdateEntityInfo;
import api_specification.by.imsha.server.city_management.v2.server.model.LocalizedCityInfo;
import by.imsha.domain.LocalizedBaseInfo;
import by.imsha.domain.LocalizedCity;
import by.imsha.features.common.mapper.PageSortMapper;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collections;
import java.util.Map;
import java.util.List;

import static by.imsha.features.city.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        implementationName = "cityMapper" + COMPONENT_VERSION,
        uses = PageSortMapper.class)
public interface CityMapper {
    by.imsha.domain.dto.CityInfo toInput(CityInfo input);

    City toCity(by.imsha.infrastructure.persistence.city.entity.City source);

    @Mapping(target = "content", expression = "java(toItems(source.getContent()))")
    CityPage toPage(Page<by.imsha.infrastructure.persistence.city.entity.City> source);

    List<City> toItems(List<by.imsha.infrastructure.persistence.city.entity.City> source);

    CityPagePageable toPageable(Pageable source);

    UpdateEntityInfo toUpdate(by.imsha.domain.dto.UpdateEntityInfo source);

    by.imsha.domain.dto.LocalizedCityInfo toInput(LocalizedCityInfo input);

    Map<String, Map<String, String>> toLocalizedInfo(Map<String, LocalizedBaseInfo> source);

    default Map<String, String> toLocalizedCity(LocalizedBaseInfo source) {
        if (source instanceof LocalizedCity city) {
            return Collections.singletonMap("name", city.getName());
        }
        return source == null ? null : Map.of();
    }
}
