package by.imsha.features.cors.management.v2.mapper;

import api_specification.by.imsha.server.cors_management.v2.server.model.Cors;
import api_specification.by.imsha.server.cors_management.v2.server.model.CorsInfo;
import api_specification.by.imsha.server.cors_management.v2.server.model.CorsPage;
import api_specification.by.imsha.server.cors_management.v2.server.model.CorsPagePageable;
import api_specification.by.imsha.server.cors_management.v2.server.model.UpdateEntityInfo;
import by.imsha.features.common.mapper.PageSortMapper;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static by.imsha.features.cors.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        implementationName = "corsMapper" + COMPONENT_VERSION,
        uses = PageSortMapper.class)
public interface CorsMapper {
    by.imsha.domain.dto.CorsInfo toInput(CorsInfo input);

    Cors toCors(by.imsha.infrastructure.persistence.cors.entity.Cors source);

    @Mapping(target = "content", expression = "java(toItems(source.getContent()))")
    CorsPage toPage(Page<by.imsha.infrastructure.persistence.cors.entity.Cors> source);

    List<Cors> toItems(List<by.imsha.infrastructure.persistence.cors.entity.Cors> source);

    CorsPagePageable toPageable(Pageable source);

    UpdateEntityInfo toUpdate(by.imsha.domain.dto.UpdateEntityInfo source);
}
