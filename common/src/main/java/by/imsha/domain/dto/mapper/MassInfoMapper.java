package by.imsha.domain.dto.mapper;

import by.imsha.domain.DeprecatedMass;
import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.infrastructure.persistence.parish.entity.Parish;
import by.imsha.domain.dto.AdminMassInfo;
import by.imsha.domain.dto.CityName;
import by.imsha.domain.dto.MassInfo;
import by.imsha.domain.dto.MassParishInfo;
import by.imsha.domain.dto.UpdateMassInfo;
import by.imsha.domain.city.service.CityDomainService;
import by.imsha.domain.parish.service.ParishDomainService;
import by.imsha.utils.UserLocaleHolder;
import org.mapstruct.InheritConfiguration;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValueCheckStrategy;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.springframework.beans.factory.annotation.Autowired;

import static by.imsha.utils.LocalizedUtils.getLocalizedMassNotes;

/**
 * @author Alena Misan
 */
@Mapper(uses = ParishInfoMapper.class,
        nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        componentModel = "spring")
public abstract class MassInfoMapper {

    @Autowired
    ParishDomainService parishService;

    @Autowired
    MassParishInfoMapper massParishInfoMapper;

    @Autowired
    CityDomainService cityService;

    @Autowired
    CityNameMapper cityNameMapper;

    @Mapping(source = "mass", target = "info")
    @Mapping(source = "mass", target = "parish")
    @Mapping(source = "mass", target = "city")
    public abstract MassInfo toMassInfo(Mass mass);

    @InheritConfiguration(name = "toMassInfo")
    public abstract AdminMassInfo toAdminMassInfo(Mass mass);

    public abstract void updateMassFromDTO(UpdateMassInfo massInfo, @MappingTarget DeprecatedMass mass);

    protected String convertNotesToInfo(final Mass mass) {
        return getLocalizedMassNotes(mass, UserLocaleHolder.getUserLocale().orElse(null));
    }

    protected MassParishInfo extractMassParishInfo(Mass mass) {
        Parish parish = parishService.getParish(mass.getParishId()).get();
        return massParishInfoMapper.toMassParishInfo(parish);
    }

    protected CityName extractCityInfo(Mass mass) {
        return cityService.retrieveCity(mass.getCityId())
                .map(cityNameMapper::mapToCityName)
                .orElse(null);
    }
}
