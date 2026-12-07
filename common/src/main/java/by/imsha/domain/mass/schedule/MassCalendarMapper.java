package by.imsha.domain.mass.schedule;

import by.imsha.infrastructure.persistence.mass.entity.Mass.CalendarDescription;
import by.imsha.mass.scheduling.domain.CalendarSchedule;
import by.imsha.mass.scheduling.domain.ScheduleRule;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

import java.time.ZoneId;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface MassCalendarMapper {
    default ScheduleRule toScheduleRule(CalendarDescription calendar) {
        return ScheduleRule.parse(new CalendarSchedule(
                calendar.dtstart(), calendar.rrule(), ZoneId.of(calendar.timezone()), calendar.exdates()));
    }
}
