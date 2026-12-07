package by.imsha.mass.scheduling.application;

import by.imsha.mass.scheduling.domain.CalendarSchedule;
import by.imsha.mass.scheduling.domain.ScheduleRule;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScheduleRecurrenceTest {
    private static final ZoneId MINSK = ZoneId.of("Europe/Minsk");

    @Test
    void expandsOrdinalWeekdays() {
        assertDates("1MO", "2026-01-05", "2026-01-05", "2026-02-02", "2026-03-02");
        assertDates("-1SU", "2026-01-25", "2026-01-25", "2026-02-22", "2026-03-29");
        assertDates("5FR", "2026-01-30", "2026-01-30");
    }

    @Test
    void includesUntilAndExcludesACancelledDate() {
        var rule = ScheduleRule.parse(new CalendarSchedule(Instant.parse("2026-01-05T05:00:00Z"),
                "FREQ=MONTHLY;BYDAY=1MO;UNTIL=20260302T050000Z",
                MINSK,
                List.of(Instant.parse("2026-02-02T05:00:00Z"))));

        assertThat(rule.contains(Instant.parse("2026-02-02T05:00:00Z"))).isTrue();
        assertThat(rule.contains(Instant.parse("2026-03-02T05:00:00Z"))).isTrue();
        assertThat(rule.contains(Instant.parse("2026-04-06T05:00:00Z"))).isFalse();
        assertThat(rule.occurrences(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-05-01"), MINSK))
                .containsExactly(LocalDateTime.parse("2026-01-05T08:00"), LocalDateTime.parse("2026-03-02T08:00"));
    }

    @Test
    void retainsHistoricalOccurrencesFromAStoredAnchor() {
        var rule = ScheduleRule.parse(new CalendarSchedule(Instant.parse("1959-12-21T05:00:00Z"),
                "FREQ=WEEKLY;BYDAY=MO", MINSK));
        assertThat(rule.occurrences(LocalDate.parse("1960-01-01"), LocalDate.parse("1960-01-11"), MINSK))
                .containsExactly(LocalDateTime.parse("1960-01-04T08:00"));
    }

    @Test
    void retainsLocalTimeThroughBothSeasonalTransitions() {
        var berlin = ZoneId.of("Europe/Berlin");
        var start = Instant.parse("2026-03-22T07:00:00Z");
        var excluded = Instant.parse("2026-03-29T06:00:00Z");
        var end = Instant.parse("2026-10-25T07:00:00Z");
        var rule = ScheduleRule.parse(new CalendarSchedule(start,
                "FREQ=WEEKLY;BYDAY=SU;UNTIL=20261025T070000Z", berlin, List.of(excluded)));

        assertThat(rule.occurrences(start, Instant.parse("2026-04-06T00:00:00Z")))
                .containsExactly(start, Instant.parse("2026-04-05T06:00:00Z"));
        assertThat(rule.contains(excluded)).isTrue();
        assertThat(rule.contains(Instant.parse("2026-03-29T07:00:00Z"))).isFalse();
        assertThat(rule.occurrences(Instant.parse("2026-10-17T00:00:00Z"), end.plusSeconds(1)))
                .containsExactly(Instant.parse("2026-10-18T06:00:00Z"), end);
        assertThat(rule.contains(Instant.parse("2026-11-01T07:00:00Z"))).isFalse();
    }

    private static void assertDates(String byDay, String start, String... expected) {
        var schedule = new CalendarSchedule(Instant.parse(start + "T05:00:00Z"),
                "FREQ=MONTHLY;BYDAY=" + byDay, MINSK);
        assertThat(ScheduleRule.parse(schedule)
                .occurrences(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-04-01"), MINSK)
                .map(LocalDateTime::toLocalDate).map(LocalDate::toString)).containsExactly(expected);
    }
}
