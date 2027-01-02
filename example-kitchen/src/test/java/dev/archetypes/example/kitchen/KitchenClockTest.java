package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

/** "Now" for the kitchen: the app's Clock bean when there is one, the system's UTC clock when not. */
class KitchenClockTest {

    private static final Instant LATE_EVENING = Instant.parse("2027-06-01T22:30:00Z");

    @Test
    void usesTheClockBeanWhenThereIsOne() {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("clock", Clock.fixed(LATE_EVENING, ZoneOffset.UTC));

        KitchenClock clock = new KitchenClock(beans.getBeanProvider(Clock.class));

        assertThat(clock.now()).isEqualTo(LATE_EVENING);
    }

    @Test
    void todayIsTheDateInTheGivenZone() {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("clock", Clock.fixed(LATE_EVENING, ZoneOffset.UTC));

        KitchenClock clock = new KitchenClock(beans.getBeanProvider(Clock.class));

        assertThat(clock.today(ZoneId.of("UTC"))).isEqualTo(LocalDate.of(2027, 6, 1));
        assertThat(clock.today(ZoneId.of("Europe/London"))).isEqualTo(LocalDate.of(2027, 6, 1));
        assertThat(clock.today(ZoneId.of("Asia/Tokyo"))).isEqualTo(LocalDate.of(2027, 6, 2));
    }

    @Test
    void fallsBackToTheSystemClockInUtc() {
        KitchenClock clock = new KitchenClock(new StaticListableBeanFactory().getBeanProvider(Clock.class));

        Instant before = Instant.now();
        Instant now = clock.now();

        assertThat(now).isBetween(before, Instant.now());
    }
}
