package dev.archetypes.product;

import static dev.archetypes.product.PriceTest.gbp;
import static dev.archetypes.product.ServiceDeliveryStatus.CANCELLED;
import static dev.archetypes.product.ServiceDeliveryStatus.COMPLETED;
import static dev.archetypes.product.ServiceDeliveryStatus.EXECUTING;
import static dev.archetypes.product.ServiceDeliveryStatus.SCHEDULED;
import static dev.archetypes.product.ServiceTypeTest.CLOSES;
import static dev.archetypes.product.ServiceTypeTest.HAIRCUT;
import static dev.archetypes.product.ServiceTypeTest.HAIRCUT_PRODUCT;
import static dev.archetypes.product.ServiceTypeTest.OPENS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ServiceInstanceTest {

    static final SerialNumber SLOT = new SerialNumber("CUT-0001");
    static final ProductInstance CUT = new ProductInstance(SLOT, HAIRCUT_PRODUCT, null, null);
    static final Instant NINE = Instant.parse("2027-03-01T09:00:00Z");
    static final Instant NINE_THIRTY = Instant.parse("2027-03-01T09:30:00Z");
    static final Instant TEN = Instant.parse("2027-03-01T10:00:00Z");

    static ServiceInstance with(ServiceDeliveryStatus status, Instant start, Instant end) {
        return new ServiceInstance(HAIRCUT, CUT, status, NINE, NINE_THIRTY, start, end);
    }

    @Test
    @DisplayName("§7.26 a service instance is one delivery of a service type")
    void wrapsProductInstance() {
        ServiceInstance cut = with(SCHEDULED, null, null);

        assertThat(cut.serviceType()).isEqualTo(HAIRCUT);
        assertThat(cut.instance()).isEqualTo(CUT);
        assertThat(cut.serialNumber()).isEqualTo(SLOT);
        assertThat(cut.status()).isEqualTo(SCHEDULED);
        assertThat(cut.scheduledStart()).isEqualTo(NINE);
        assertThat(cut.scheduledEnd()).isEqualTo(NINE_THIRTY);
        assertThat(cut.start()).isNull();
        assertThat(cut.end()).isNull();
    }

    @Test
    @DisplayName("§7.26 a service instance needs a type, an instance and a status")
    void requiredFields() {
        assertThatThrownBy(() -> new ServiceInstance(null, CUT, SCHEDULED, null, null, null, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("serviceType");
        assertThatThrownBy(() -> new ServiceInstance(HAIRCUT, null, SCHEDULED, null, null, null, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("instance");
        assertThatThrownBy(() -> new ServiceInstance(HAIRCUT, CUT, null, null, null, null, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("status");
    }

    @Test
    @DisplayName("§7.26 the instance is of the service type's product type")
    void sameType() {
        ProductType shave = new ProductType(new ProductIdentifier("SHAVE"), "Shave", null, List.of(), List.of(),
                List.of(new Price(gbp("10"))));
        ProductInstance aShave = new ProductInstance(new SerialNumber("SH-1"), shave, null, null);

        assertThatThrownBy(() -> new ServiceInstance(HAIRCUT, aShave, SCHEDULED, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26")
                .hasMessageContaining("SHAVE");
    }

    @Test
    @DisplayName("§7.26 a service instance's serial number identifies the delivery")
    void needsSerialNumber() {
        ProductInstance unnumbered = new ProductInstance(null, HAIRCUT_PRODUCT, null, null);

        assertThatThrownBy(() -> new ServiceInstance(HAIRCUT, unnumbered, SCHEDULED, null, null, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
    }

    @Test
    @DisplayName("§7.26 scheduled times are optional, and the scheduled end is after the scheduled start")
    void scheduledTimes() {
        assertThat(new ServiceInstance(HAIRCUT, CUT, SCHEDULED, null, null, null, null).scheduledStart()).isNull();
        assertThat(new ServiceInstance(HAIRCUT, CUT, SCHEDULED, NINE, null, null, null).scheduledEnd()).isNull();
        assertThat(new ServiceInstance(HAIRCUT, CUT, SCHEDULED, null, TEN, null, null).scheduledEnd()).isEqualTo(TEN);

        assertThatThrownBy(() -> new ServiceInstance(HAIRCUT, CUT, SCHEDULED, NINE, NINE, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> new ServiceInstance(HAIRCUT, CUT, SCHEDULED, TEN, NINE, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
    }

    @Test
    @DisplayName("§7.26 a scheduled instance hasn't started or ended")
    void scheduledHasNoActualTimes() {
        assertThatThrownBy(() -> with(SCHEDULED, NINE, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> with(SCHEDULED, null, TEN))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
    }

    @Test
    @DisplayName("§7.26 an executing instance has started but not ended")
    void executingHasStartOnly() {
        assertThat(with(EXECUTING, NINE, null).start()).isEqualTo(NINE);

        assertThatThrownBy(() -> with(EXECUTING, null, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> with(EXECUTING, NINE, TEN))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
    }

    @Test
    @DisplayName("§7.26 a completed instance has started and ended, not before it started")
    void completedHasBoth() {
        assertThat(with(COMPLETED, NINE, TEN).end()).isEqualTo(TEN);
        assertThat(with(COMPLETED, NINE, NINE).end()).isEqualTo(NINE);

        assertThatThrownBy(() -> with(COMPLETED, NINE, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> with(COMPLETED, null, TEN))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> with(COMPLETED, TEN, NINE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
    }

    @Test
    @DisplayName("§7.26 a cancelled instance has both actual times or neither")
    void cancelledHasBothOrNeither() {
        assertThat(with(CANCELLED, null, null).start()).isNull();
        assertThat(with(CANCELLED, NINE, TEN).end()).isEqualTo(TEN);

        assertThatThrownBy(() -> with(CANCELLED, NINE, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> with(CANCELLED, null, TEN))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> with(CANCELLED, TEN, NINE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
    }

    @Test
    @DisplayName("§7.26 service instances with the same serial number are the same delivery")
    void equalityBySerialNumber() {
        ServiceInstance scheduled = with(SCHEDULED, null, null);
        ServiceInstance done = with(COMPLETED, NINE, TEN);
        ServiceInstance other = new ServiceInstance(HAIRCUT,
                new ProductInstance(new SerialNumber("CUT-0002"), HAIRCUT_PRODUCT, null, null),
                SCHEDULED, null, null, null, null);

        assertThat(done).isEqualTo(scheduled).hasSameHashCodeAs(scheduled);
        assertThat(other).isNotEqualTo(scheduled);
        assertThat(scheduled).isNotEqualTo(CUT);
    }

    static ServiceInstance booked() {
        return ServiceInstance.schedule(HAIRCUT, CUT, NINE, NINE_THIRTY);
    }

    @Test
    @DisplayName("§7.26 a delivery starts out scheduled")
    void schedule() {
        ServiceInstance cut = booked();

        assertThat(cut.status()).isEqualTo(SCHEDULED);
        assertThat(cut.scheduledStart()).isEqualTo(NINE);
        assertThat(cut.scheduledEnd()).isEqualTo(NINE_THIRTY);
        assertThat(cut.start()).isNull();
        assertThat(ServiceInstance.schedule(HAIRCUT, CUT, null, null).scheduledStart()).isNull();
    }

    @Test
    @DisplayName("§7.26 a scheduled delivery can be rescheduled, keeping its identity")
    void reschedule() {
        ServiceInstance moved = booked().reschedule(NINE_THIRTY, TEN);

        assertThat(moved.status()).isEqualTo(SCHEDULED);
        assertThat(moved.scheduledStart()).isEqualTo(NINE_THIRTY);
        assertThat(moved.scheduledEnd()).isEqualTo(TEN);
        assertThat(moved).isEqualTo(booked());
        ServiceInstance unslotted = moved.reschedule(null, null);
        assertThat(unslotted.scheduledStart()).isNull();
        assertThat(unslotted.scheduledEnd()).isNull();
    }

    @Test
    @DisplayName("§7.26 scheduling stays within the service type's period of operation")
    void scheduleWithinPeriod() {
        Instant before = OPENS.minusSeconds(60);
        Instant after = CLOSES.plusSeconds(60);

        assertThatThrownBy(() -> ServiceInstance.schedule(HAIRCUT, CUT, before, NINE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> ServiceInstance.schedule(HAIRCUT, CUT, CLOSES, after))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> ServiceInstance.schedule(HAIRCUT, CUT, NINE, after))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> ServiceInstance.schedule(HAIRCUT, CUT, null, OPENS))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> booked().reschedule(before, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");

        assertThat(ServiceInstance.schedule(HAIRCUT, CUT, OPENS, CLOSES).scheduledEnd()).isEqualTo(CLOSES);
        ServiceType open = new ServiceType(HAIRCUT_PRODUCT, new ValidityPeriod(null, null));
        assertThat(ServiceInstance.schedule(open, CUT, before, after).scheduledStart()).isEqualTo(before);
    }

    @Test
    @DisplayName("§7.26 a scheduled delivery executes, then completes")
    void executeThenComplete() {
        ServiceInstance executing = booked().execute(NINE);
        assertThat(executing.status()).isEqualTo(EXECUTING);
        assertThat(executing.start()).isEqualTo(NINE);
        assertThat(executing.end()).isNull();

        ServiceInstance done = executing.complete(NINE_THIRTY);
        assertThat(done.status()).isEqualTo(COMPLETED);
        assertThat(done.start()).isEqualTo(NINE);
        assertThat(done.end()).isEqualTo(NINE_THIRTY);
        assertThat(done.scheduledStart()).isEqualTo(NINE);
        assertThat(done).isEqualTo(booked());
    }

    @Test
    @DisplayName("§7.26 a delivery can execute when the service is no longer offered")
    void executeWhenNoLongerOffered() {
        Instant late = CLOSES.plusSeconds(3600);
        assertThat(ServiceInstance.schedule(HAIRCUT, CUT, null, null).execute(late).start()).isEqualTo(late);
    }

    @Test
    @DisplayName("§7.26 a delivery can't complete before it started")
    void completeNotBeforeStart() {
        assertThatThrownBy(() -> booked().execute(NINE_THIRTY).complete(NINE))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§7.26");
    }

    @Test
    @DisplayName("§7.26 a scheduled delivery can be cancelled before it starts")
    void cancelScheduled() {
        ServiceInstance cancelled = booked().cancel(NINE);

        assertThat(cancelled.status()).isEqualTo(CANCELLED);
        assertThat(cancelled.start()).isNull();
        assertThat(cancelled.end()).isNull();
    }

    @Test
    @DisplayName("§7.26 an executing delivery can be cancelled, ending when it stopped")
    void cancelExecuting() {
        ServiceInstance cancelled = booked().execute(NINE).cancel(NINE_THIRTY);

        assertThat(cancelled.status()).isEqualTo(CANCELLED);
        assertThat(cancelled.start()).isEqualTo(NINE);
        assertThat(cancelled.end()).isEqualTo(NINE_THIRTY);
    }

    @Test
    @DisplayName("§7.26 transitions need a time")
    void transitionsNeedTime() {
        assertThatThrownBy(() -> booked().execute(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("at");
        assertThatThrownBy(() -> booked().execute(NINE).complete(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("at");
        assertThatThrownBy(() -> booked().cancel(null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("at");
    }

    @Test
    @DisplayName("§7.26 only the transitions of the delivery lifecycle are allowed")
    void illegalTransitions() {
        ServiceInstance executing = booked().execute(NINE);
        ServiceInstance done = executing.complete(TEN);
        ServiceInstance cancelled = booked().cancel(NINE);

        assertThatThrownBy(() -> executing.reschedule(NINE, TEN))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§7.26")
                .hasMessageContaining("EXECUTING");
        assertThatThrownBy(() -> executing.execute(NINE)).isInstanceOf(RuleViolationException.class);
        assertThatThrownBy(() -> booked().complete(NINE)).isInstanceOf(RuleViolationException.class);
        for (ServiceInstance ended : List.of(done, cancelled)) {
            assertThatThrownBy(() -> ended.reschedule(NINE, TEN)).isInstanceOf(RuleViolationException.class);
            assertThatThrownBy(() -> ended.execute(TEN)).isInstanceOf(RuleViolationException.class);
            assertThatThrownBy(() -> ended.complete(TEN)).isInstanceOf(RuleViolationException.class);
            assertThatThrownBy(() -> ended.cancel(TEN))
                    .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§7.26");
        }
    }
}
