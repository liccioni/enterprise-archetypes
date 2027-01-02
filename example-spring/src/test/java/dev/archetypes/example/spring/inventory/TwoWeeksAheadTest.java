package dev.archetypes.example.spring.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.product.ServiceType;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TwoWeeksAheadTest {

    private static final Instant NOW = Instant.parse("2027-01-04T09:00:00Z");
    private final TwoWeeksAhead manager = new TwoWeeksAhead(14);

    private static ServiceInstance slotStarting(Instant start) {
        ProductType type = InventoryFixtures.type("INSTALL-T", "Installation", "45.00");
        ServiceType service = new ServiceType(type);
        return ServiceInstance.schedule(service,
                new ProductInstance(new SerialNumber("INSTALL-T-0001"), type, null, null, null),
                start, start.plus(Duration.ofHours(2)));
    }

    @Test
    void releasesASlotStartingWithin14Days() {
        assertThat(manager.releaseServiceInstance(slotStarting(NOW.plus(Duration.ofDays(1))), NOW)).isTrue();
        assertThat(manager.releaseServiceInstance(slotStarting(NOW.plus(Duration.ofDays(14))), NOW)).isTrue();
    }

    @Test
    void holdsBackASlotStartingLater() {
        assertThat(manager.releaseServiceInstance(slotStarting(NOW.plus(Duration.ofDays(14)).plusSeconds(1)), NOW))
                .isFalse();
    }

    @Test
    void neverReleasesASlotThatHasAlreadyStarted() {
        assertThat(manager.releaseServiceInstance(slotStarting(NOW.minus(Duration.ofHours(1))), NOW)).isFalse();
        assertThat(manager.releaseServiceInstance(slotStarting(NOW), NOW)).isFalse();
    }

    @Test
    void describesItself() {
        assertThat(manager.description()).isEqualTo("Puts a slot on sale 14 days before it starts");
    }

    @Test
    void aNonDefaultHorizonChangesWhatIsOnSale() {
        TwoWeeksAhead week = new TwoWeeksAhead(7);
        assertThat(week.releaseServiceInstance(slotStarting(NOW.plus(Duration.ofDays(7))), NOW)).isTrue();
        assertThat(week.releaseServiceInstance(slotStarting(NOW.plus(Duration.ofDays(8))), NOW)).isFalse();
        assertThat(week.description()).isEqualTo("Puts a slot on sale 7 days before it starts");
        assertThat(new TwoWeeksAhead(1).description()).isEqualTo("Puts a slot on sale 1 day before it starts");
    }

    @Test
    void aHorizonBelowOneDayIsRefused() {
        assertThatThrownBy(() -> new TwoWeeksAhead(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
