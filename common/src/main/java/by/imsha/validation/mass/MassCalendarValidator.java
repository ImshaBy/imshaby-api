package by.imsha.validation.mass;

import by.imsha.infrastructure.persistence.mass.entity.Mass.CalendarDescription;
import by.imsha.mass.scheduling.domain.CalendarSchedule;
import by.imsha.mass.scheduling.domain.ScheduleRule;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.DateTimeException;

public class MassCalendarValidator implements ConstraintValidator<ValidMassCalendar, CalendarDescription> {
    @Override
    public boolean isValid(CalendarDescription calendar, ConstraintValidatorContext context) {
        if (calendar == null) {
            return true; // @NotNull reports a missing calendar.
        }
        var start = calendar.dtstart();
        var timezone = TimezoneValidator.parse(calendar.timezone());
        if (start == null || start.getNano() != 0 || calendar.rrule() == null || calendar.rrule().isBlank()) {
            return false;
        }
        if (timezone == null) {
            return true; // @ValidTimezone reports the invalid field.
        }
        try {
            var rule = ScheduleRule.parse(new CalendarSchedule(start, calendar.rrule(), timezone, calendar.exdates()));
            return rule.contains(start);
        } catch (IllegalArgumentException | DateTimeException invalidCalendar) {
            return false;
        }
    }
}
