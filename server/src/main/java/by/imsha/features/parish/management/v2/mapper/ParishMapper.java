package by.imsha.features.parish.management.v2.mapper;

import api_specification.by.imsha.server.parish_management.v2.server.model.CascadeResult;
import api_specification.by.imsha.server.parish_management.v2.server.model.CoordinateInput;
import api_specification.by.imsha.server.parish_management.v2.server.model.LocalizedParishInfo;
import api_specification.by.imsha.server.parish_management.v2.server.model.Parish;
import api_specification.by.imsha.server.parish_management.v2.server.model.ParishInfo;
import api_specification.by.imsha.server.parish_management.v2.server.model.ParishInput;
import api_specification.by.imsha.server.parish_management.v2.server.model.ParishStateInfo;
import api_specification.by.imsha.server.parish_management.v2.server.model.UpdateEntityInfo;
import by.imsha.domain.Coordinate;
import by.imsha.domain.LocalizedBaseInfo;
import by.imsha.domain.LocalizedParish;
import by.imsha.domain.dto.CascadeUpdateEntityInfo;
import by.imsha.serializers.CustomLocalDateTimeSerializer;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static by.imsha.features.parish.management.v2.FeatureMetadata.COMPONENT_VERSION;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING,
        implementationName = "parishMapper" + COMPONENT_VERSION,
        uses = CustomLocalDateTimeSerializer.class)
public interface ParishMapper {
    by.imsha.infrastructure.persistence.parish.entity.Parish toInput(ParishInput input);

    by.imsha.domain.dto.ParishInfo toInput(ParishInfo input);

    by.imsha.domain.dto.LocalizedParishInfo toInput(LocalizedParishInfo input);

    by.imsha.domain.dto.ParishStateInfo toInput(ParishStateInfo input);

    Parish toParish(by.imsha.infrastructure.persistence.parish.entity.Parish source);

    List<Parish> toParishes(List<by.imsha.infrastructure.persistence.parish.entity.Parish> source);

    Map<String, Map<String, String>> toLocalizedInfo(Map<String, LocalizedBaseInfo> source);

    Map<String, LocalizedBaseInfo> toStoredLocalizedInfo(Map<String, Map<String, Object>> source);

    ParishStateInfo toState(by.imsha.domain.dto.ParishStateInfo source);

    UpdateEntityInfo toUpdate(by.imsha.domain.dto.UpdateEntityInfo source);

    @Mapping(target = "relatedEntities", ignore = true)
    CascadeResult toSimpleResult(by.imsha.domain.dto.UpdateEntityInfo source);

    CascadeResult toCascadeResult(CascadeUpdateEntityInfo source);

    default CascadeResult toCascadeResult(by.imsha.domain.dto.UpdateEntityInfo source) {
        return source instanceof CascadeUpdateEntityInfo cascade ? toCascadeResult(cascade) : toSimpleResult(source);
    }

    default Map<String, String> toLocalizedParish(LocalizedBaseInfo source) {
        if (source instanceof LocalizedParish parish) {
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("name", parish.getName());
            fields.put("shortName", parish.getShortName());
            fields.put("address", parish.getAddress());
            return fields;
        }
        return source == null ? null : Map.of();
    }

    default Coordinate toStoredCoordinate(CoordinateInput input) {
        if (input == null) {
            return null;
        }
        try {
            Coordinate coordinate = new Coordinate();
            if (input.getLatitude() != null) {
                coordinate.setLatitude(input.getLatitude());
            }
            if (input.getLongitude() != null) {
                coordinate.setLongitude(input.getLongitude());
            }
            return coordinate;
        } catch (IllegalArgumentException ex) {
            // Invalid coordinates previously failed while reading the HTTP request.
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid parish coordinates", ex);
        }
    }

    // The existing create contract reads each entry as LocalizedBaseInfo, whose wire shape is empty.
    default LocalizedBaseInfo toStoredLocalization(Map<String, Object> source) {
        return source == null ? null : new LocalizedBaseInfo();
    }
}
