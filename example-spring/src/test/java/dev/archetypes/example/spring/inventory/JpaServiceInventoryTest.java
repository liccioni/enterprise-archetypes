package dev.archetypes.example.spring.inventory;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.BOB;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.CAROL;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T1;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T2;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.WIDGET;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.instance;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.type;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.testing.Reloading;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.inventory.CapacityManager;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.InventoryEntry;
import dev.archetypes.inventory.Reservation;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.inventory.ReservationOutcome;
import dev.archetypes.inventory.ReservationRequest;
import dev.archetypes.inventory.ReservationStatus;
import dev.archetypes.inventory.ServiceInventoryEntry;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.Batch;
import dev.archetypes.product.BatchIdentifier;
import dev.archetypes.product.ProductFeatureInstance;
import dev.archetypes.product.ProductFeatureType;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceDeliveryStatus;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.product.ServiceType;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleSet;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * The cases of the library's {@code ServiceInventoryTest} (service entries, deliveries in stock, the period queries
 * and capacity management, §8.6–8.7), against the database, every call reloading through {@link Reloading}. The
 * capacity managers are beans, since the inventory stores a capacity manager by its bean name. Plus round trips and
 * what is particular to storing services: an unregistered capacity manager.
 */
@DataJpaTest
@Import({JpaInventory.class, CurrencyRegistry.class, CapacityManagers.class,
        JpaServiceInventoryTest.Managers.class})
class JpaServiceInventoryTest {

    static final ProductType HAIRCUT_PRODUCT = type("haircut", "Haircut", "20.00");
    static final ServiceType HAIRCUT = new ServiceType(HAIRCUT_PRODUCT);
    static final ProductIdentifier CUT = HAIRCUT_PRODUCT.id();

    static final Instant NINE = Instant.parse("2027-03-01T09:00:00Z");
    static final Instant NINE_THIRTY = Instant.parse("2027-03-01T09:30:00Z");
    static final Instant TEN = Instant.parse("2027-03-01T10:00:00Z");
    static final Instant TEN_THIRTY = Instant.parse("2027-03-01T10:30:00Z");
    static final Instant ELEVEN = Instant.parse("2027-03-01T11:00:00Z");

    private static final RuleSet ADULTS = RuleSet.of("adults", Rule.builder("adult").proposition("adult").build());
    private static final RuleSet OVER_18 = RuleSet.of("over18", Rule.builder("adult")
            .variable("age").variable("adultAge").operator(Operator.GREATER_THAN_OR_EQUAL_TO).build());

    // ---- the airline example of §8.7, Tables 8.4–8.5: economy seats on one London–Paris flight ----

    static final ProductType ECONOMY_PRODUCT = type("LHR-CDG-economy", "London to Paris, economy", "30.00");
    static final ServiceType ECONOMY = new ServiceType(ECONOMY_PRODUCT);
    static final Instant DEPARTURE = Instant.parse("2027-04-01T10:00:00Z");
    static final Instant ARRIVAL = DEPARTURE.plus(Duration.ofMinutes(75));

    /** Table 8.4's 80 economy seats: 50 on sale from the start, 20 held back to 21 days out, 10 to 7 days out. */
    static final Set<SerialNumber> HELD_TO_21_DAYS = seatSerials(51, 20);
    static final Set<SerialNumber> HELD_TO_7_DAYS = seatSerials(71, 10);

    /** The app's capacity managers, as beans: the inventory stores a capacity manager by its bean name. */
    @TestConfiguration
    static class Managers {

        @Bean
        CapacityManager yieldManager() {
            return (seat, at) -> {
                Duration beforeDeparture = Duration.between(at, seat.scheduledStart());
                if (HELD_TO_7_DAYS.contains(seat.serialNumber())) {
                    return beforeDeparture.compareTo(Duration.ofDays(7)) <= 0;
                }
                if (HELD_TO_21_DAYS.contains(seat.serialNumber())) {
                    return beforeDeparture.compareTo(Duration.ofDays(21)) <= 0;
                }
                return true;
            };
        }

        @Bean
        CapacityManager releaseAll() {
            return (delivery, at) -> true;
        }
    }

    @Autowired
    Inventory jpaInventory;

    @Autowired
    TestEntityManager entityManager;

    @Autowired
    CapacityManager yieldManager;

    @Autowired
    CapacityManager releaseAll;

    private Inventory inventory;

    @BeforeEach
    void reloadEveryCall() {
        inventory = Reloading.everyCall(Inventory.class, jpaInventory, entityManager);
    }

    static ServiceInstance slot(String serial, Instant start, Instant end) {
        return ServiceInstance.schedule(HAIRCUT, instance(HAIRCUT_PRODUCT, serial), start, end);
    }

    private static ReservationRequest cuts(String id, Instant received, int number, PartySummary requester) {
        return new ReservationRequest(new ReservationIdentifier(id), CUT, received, number, requester,
                List.of(requester), null);
    }

    private static Set<SerialNumber> seatSerials(int first, int count) {
        return Set.copyOf(IntStream.range(first, first + count)
                .mapToObj(n -> new SerialNumber("seat-" + n)).toList());
    }

    // ---- entries (ServiceInventoryTest.Entries) ----

    @Test
    @DisplayName("§8.6 a service entry is found both as a service entry and as a plain entry")
    void found() {
        ServiceInventoryEntry entry = new ServiceInventoryEntry(HAIRCUT, ADULTS, null, null);
        inventory.addServiceInventoryEntry(entry);
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));

        assertThat(inventory.findServiceInventoryEntry(CUT)).contains(entry);
        assertThat(inventory.findInventoryEntry(CUT)).contains(entry.entry());
        assertThat(inventory.findServiceInventoryEntry(WIDGET.id())).isEmpty();
        assertThat(inventory.findServiceInventoryEntry(new ProductIdentifier("unknown"))).isEmpty();
        assertThat(inventory.productTypes()).containsExactly(HAIRCUT_PRODUCT, WIDGET);
    }

    @Test
    @DisplayName("§8.6 adding a service entry again replaces it and keeps its stock")
    void replaced() {
        inventory.addServiceInstance(slot("cut-1", NINE, NINE_THIRTY), T1);
        assertThat(inventory.findServiceInventoryEntry(CUT)).contains(new ServiceInventoryEntry(HAIRCUT));

        ServiceInventoryEntry adultsOnly = new ServiceInventoryEntry(HAIRCUT, ADULTS, null, null);
        inventory.addServiceInventoryEntry(adultsOnly);

        assertThat(inventory.findServiceInventoryEntry(CUT)).contains(adultsOnly);
        assertThat(inventory.findInventoryEntry(CUT)).contains(adultsOnly.entry());
        assertThat(inventory.serviceInstances(CUT)).containsExactly(slot("cut-1", NINE, NINE_THIRTY));
    }

    @Test
    @DisplayName("§8.6 an entry is for goods or for services, never both")
    void kindFixed() {
        inventory.addServiceInventoryEntry(new ServiceInventoryEntry(HAIRCUT));
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        ServiceType widgetService = new ServiceType(WIDGET);

        assertThatThrownBy(() -> inventory.addInventoryEntry(new InventoryEntry(HAIRCUT_PRODUCT)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§8.6");
        assertThatThrownBy(() -> inventory.addServiceInventoryEntry(new ServiceInventoryEntry(widgetService)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§8.6");
        assertThatThrownBy(() -> inventory.addProductInstance(instance(HAIRCUT_PRODUCT, "cut-1"), T1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§8.6");
        assertThatThrownBy(() -> inventory.addServiceInstance(
                ServiceInstance.schedule(widgetService, instance(WIDGET, "w-1"), null, null), T1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§8.6");
        assertThat(inventory.productInstances(CUT)).isEmpty();
        assertThat(inventory.productInstances(WIDGET.id())).isEmpty();
        assertThat(inventory.findServiceInventoryEntry(CUT)).contains(new ServiceInventoryEntry(HAIRCUT));
        assertThat(inventory.findServiceInventoryEntry(WIDGET.id())).isEmpty();
    }

    @Test
    @DisplayName("§8.4 removing an empty service entry removes the service entry too")
    void removed() {
        inventory.addServiceInventoryEntry(new ServiceInventoryEntry(HAIRCUT));
        inventory.removeInventoryEntry(CUT);

        assertThat(inventory.findServiceInventoryEntry(CUT)).isEmpty();
        assertThat(inventory.findInventoryEntry(CUT)).isEmpty();
        inventory.addInventoryEntry(new InventoryEntry(HAIRCUT_PRODUCT));
        assertThat(inventory.findInventoryEntry(CUT)).isPresent();
    }

    // ---- stock (ServiceInventoryTest.Stock) ----

    @Test
    @DisplayName("§8.6 a delivery in stock keeps its status beside its product instance")
    void keepsStatus() {
        ServiceInstance later = slot("cut-2", TEN, TEN_THIRTY);
        ServiceInstance earlier = slot("cut-1", NINE, NINE_THIRTY);
        inventory.addServiceInstance(later, T2);
        inventory.addServiceInstance(earlier, T1);

        assertThat(inventory.serviceInstances(CUT)).containsExactly(earlier, later);
        assertThat(inventory.productInstances(CUT)).containsExactly(earlier.instance(), later.instance());
        assertThat(inventory.findServiceInstance(earlier.serialNumber())).contains(earlier);
        assertThat(inventory.findServiceInstance(new SerialNumber("none"))).isEmpty();
        assertThat(inventory.numberAvailable(CUT)).isEqualTo(2);
        assertThat(inventory.serviceInstances(WIDGET.id())).isEmpty();
    }

    @Test
    @DisplayName("§8.9 a delivery's serial number can't already be in stock")
    void duplicateSerial() {
        inventory.addProductInstance(instance(WIDGET, "x-1"), T1);
        ProductType shave = type("shave", "Shave", "10.00");
        ServiceInstance aShave = ServiceInstance.schedule(new ServiceType(shave), instance(shave, "x-1"), null, null);

        assertThatThrownBy(() -> inventory.addServiceInstance(aShave, T1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§8.9");
        assertThat(inventory.findServiceInstance(new SerialNumber("x-1"))).isEmpty();
        assertThat(inventory.findInventoryEntry(shave.id())).isEmpty();
    }

    @Test
    @DisplayName("§8.6 only a scheduled delivery goes into stock")
    void onlyScheduled() {
        ServiceInstance executing = slot("cut-1", NINE, NINE_THIRTY).execute(NINE);

        assertThatThrownBy(() -> inventory.addServiceInstance(executing, T1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§8.6");
        assertThat(inventory.findInventoryEntry(CUT)).isEmpty();
    }

    @Test
    @DisplayName("§7.26 the inventory's copy follows the delivery through its lifecycle")
    void updated() {
        ServiceInstance cut = slot("cut-1", NINE, NINE_THIRTY);
        inventory.addServiceInstance(cut, T1);

        ServiceInstance moved = cut.reschedule(TEN, TEN_THIRTY);
        inventory.updateServiceInstance(moved);
        assertThat(inventory.findServiceInstance(cut.serialNumber()).orElseThrow().scheduledStart())
                .isEqualTo(TEN);

        ServiceInstance executing = moved.execute(TEN);
        inventory.updateServiceInstance(executing);
        inventory.updateServiceInstance(executing);
        assertThat(inventory.findServiceInstance(cut.serialNumber()).orElseThrow().status())
                .isEqualTo(ServiceDeliveryStatus.EXECUTING);
        assertThat(inventory.numberAvailable(CUT)).isZero();

        inventory.updateServiceInstance(executing.complete(TEN_THIRTY));
        assertThat(inventory.serviceInstances(CUT)).singleElement()
                .extracting(ServiceInstance::status).isEqualTo(ServiceDeliveryStatus.COMPLETED);
    }

    @Test
    @DisplayName("§7.26 a scheduled delivery can be completed or cancelled in one update")
    void scheduledToFinal() {
        ServiceInstance first = slot("cut-1", NINE, NINE_THIRTY);
        ServiceInstance second = slot("cut-2", TEN, TEN_THIRTY);
        inventory.addServiceInstance(first, T1);
        inventory.addServiceInstance(second, T1);

        inventory.updateServiceInstance(first.execute(NINE).complete(NINE_THIRTY));
        inventory.updateServiceInstance(second.cancel(T2));

        assertThat(inventory.serviceInstances(CUT)).extracting(ServiceInstance::status)
                .containsExactly(ServiceDeliveryStatus.COMPLETED, ServiceDeliveryStatus.CANCELLED);
        assertThat(inventory.numberAvailable(CUT)).isZero();
    }

    @Test
    @DisplayName("§7.26 an update can't move a delivery backwards or out of a final status")
    void noBackwardsUpdate() {
        ServiceInstance cut = slot("cut-1", NINE, NINE_THIRTY);
        ServiceInstance executing = cut.execute(NINE);
        ServiceInstance cancelled = executing.cancel(NINE_THIRTY);
        inventory.addServiceInstance(cut, T1);
        inventory.updateServiceInstance(executing);

        assertThatThrownBy(() -> inventory.updateServiceInstance(cut))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§7.26");
        inventory.updateServiceInstance(cancelled);
        assertThatThrownBy(() -> inventory.updateServiceInstance(cancelled))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> inventory.updateServiceInstance(executing))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§7.26");
        assertThat(inventory.findServiceInstance(cut.serialNumber())).get()
                .extracting(ServiceInstance::status).isEqualTo(ServiceDeliveryStatus.CANCELLED);
    }

    @Test
    @DisplayName("§7.26 a completed delivery can't be updated either")
    void noUpdateAfterCompleted() {
        ServiceInstance cut = slot("cut-1", NINE, NINE_THIRTY);
        ServiceInstance completed = cut.execute(NINE).complete(NINE_THIRTY);
        inventory.addServiceInstance(cut, T1);
        inventory.updateServiceInstance(completed);

        assertThatThrownBy(() -> inventory.updateServiceInstance(completed))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§7.26");
    }

    @Test
    @DisplayName("§8.6 only a delivery in stock can be updated, by a copy of the same service type")
    void updateNeedsStock() {
        inventory.addProductInstance(instance(WIDGET, "w-1"), T1);
        ProductType shave = type("shave", "Shave", "10.00");
        inventory.addServiceInstance(slot("cut-1", NINE, NINE_THIRTY), T1);

        assertThatThrownBy(() -> inventory.updateServiceInstance(slot("cut-9", NINE, NINE_THIRTY)))
                .isInstanceOf(NoSuchElementException.class).hasMessageContaining("cut-9");
        assertThatThrownBy(() -> inventory.updateServiceInstance(ServiceInstance.schedule(
                new ServiceType(shave), instance(shave, "w-1"), null, null)))
                .isInstanceOf(NoSuchElementException.class).hasMessageContaining("w-1");
        assertThatThrownBy(() -> inventory.updateServiceInstance(ServiceInstance.schedule(
                new ServiceType(shave), instance(shave, "cut-1"), null, null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("shave");
        assertThatThrownBy(() -> inventory.updateServiceInstance(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§8.6 an update keeps the delivery's product instance")
    void sameProductInstance() {
        ServiceInstance cut = slot("cut-1", NINE, NINE_THIRTY);
        inventory.addServiceInstance(cut, T1);
        ProductInstance batched = new ProductInstance(cut.serialNumber(), HAIRCUT_PRODUCT, null, null,
                Batch.of(new BatchIdentifier("b-1"), CUT, 10));
        ProductInstance priced = new ProductInstance(cut.serialNumber(), HAIRCUT_PRODUCT, null,
                HAIRCUT_PRODUCT.prices().getFirst());
        ProductType renamed = new ProductType(CUT, "Trim", null, null, null, HAIRCUT_PRODUCT.prices());
        ProductInstance retyped = new ProductInstance(cut.serialNumber(), renamed, null, null);

        assertThatThrownBy(() -> inventory.updateServiceInstance(
                ServiceInstance.schedule(HAIRCUT, batched, NINE, NINE_THIRTY)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cut-1");
        assertThatThrownBy(() -> inventory.updateServiceInstance(
                ServiceInstance.schedule(HAIRCUT, priced, NINE, NINE_THIRTY)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cut-1");
        assertThat(inventory.findServiceInstance(cut.serialNumber()).orElseThrow().instance().batch()).isNull();
        // ProductType equality is by identifier, so a renamed type passes the same-instance check: as in memory.
        inventory.updateServiceInstance(ServiceInstance.schedule(new ServiceType(renamed), retyped, NINE, TEN));
        assertThat(inventory.findServiceInstance(cut.serialNumber()).orElseThrow().scheduledEnd()).isEqualTo(TEN);
    }

    @Test
    @DisplayName("§8.6 an update can't change the features of the delivery's product instance")
    void sameFeatures() {
        ProductFeatureType length = new ProductFeatureType("length", null, Set.of("short", "long"));
        ProductType styled = new ProductType(new ProductIdentifier("styling"), "Styling", null, null,
                List.of(length), HAIRCUT_PRODUCT.prices());
        ServiceType styling = new ServiceType(styled);
        ServiceInstance plain = ServiceInstance.schedule(styling, instance(styled, "style-1"), NINE, TEN);
        ProductInstance withLength = new ProductInstance(plain.serialNumber(), styled,
                List.of(new ProductFeatureInstance(length, "short")), null);
        inventory.addServiceInstance(plain, T1);

        assertThatThrownBy(() -> inventory.updateServiceInstance(
                ServiceInstance.schedule(styling, withLength, NINE, TEN)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("style-1");
    }

    @Test
    @DisplayName("§7.26 an update can't change the scheduled times of a delivery no longer scheduled")
    void noRescheduleAfterScheduled() {
        ServiceInstance cut = slot("cut-1", NINE, NINE_THIRTY);
        inventory.addServiceInstance(cut, T1);
        ServiceInstance executingElsewhen = new ServiceInstance(HAIRCUT, cut.instance(),
                ServiceDeliveryStatus.EXECUTING, TEN, TEN_THIRTY, TEN, null);
        ServiceInstance endMoved = new ServiceInstance(HAIRCUT, cut.instance(),
                ServiceDeliveryStatus.EXECUTING, NINE, TEN, NINE, null);

        assertThatThrownBy(() -> inventory.updateServiceInstance(executingElsewhen))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§7.26");
        assertThatThrownBy(() -> inventory.updateServiceInstance(endMoved))
                .isInstanceOf(RuleViolationException.class).hasMessageStartingWith("§7.26");
        inventory.updateServiceInstance(cut.execute(NINE));
        assertThat(inventory.findServiceInstance(cut.serialNumber()).orElseThrow().scheduledStart())
                .isEqualTo(NINE);
    }

    @Test
    @DisplayName("§8.9 reservation status says only whether a reservation holds a delivery")
    void reservationStatusOfUnscheduled() {
        ServiceInstance cut = slot("cut-1", NINE, NINE_THIRTY);
        inventory.addServiceInstance(cut, T1);
        inventory.updateServiceInstance(cut.cancel(T1));

        assertThat(inventory.reservationStatus(cut.serialNumber())).isEqualTo(ReservationStatus.AVAILABLE);
        assertThat(inventory.numberAvailable(CUT)).isZero();
        assertThat(inventory.availableServiceInstances(CUT, ValidityPeriod.ALWAYS, T1)).isEmpty();
    }

    @Test
    @DisplayName("§8.9 a delivery leaving stock takes its status with it")
    void unstocked() {
        ServiceInstance first = slot("cut-1", NINE, NINE_THIRTY);
        ServiceInstance second = slot("cut-2", TEN, TEN_THIRTY);
        inventory.addServiceInstance(first, T1);
        inventory.addServiceInstance(second, T1);

        inventory.removeProductInstance(first.serialNumber());
        ReservationOutcome outcome = inventory.makeReservation(cuts("r-1", T1, 1, BOB), T1);
        assertThat(outcome).isInstanceOf(ReservationOutcome.Reserved.class);
        inventory.fulfilReservation(new ReservationIdentifier("r-1"));

        assertThat(inventory.findServiceInstance(first.serialNumber())).isEmpty();
        assertThat(inventory.findServiceInstance(second.serialNumber())).isEmpty();
        assertThat(inventory.serviceInstances(CUT)).isEmpty();
        inventory.removeInventoryEntry(CUT);
    }

    @Test
    @DisplayName("§8.9 only scheduled deliveries are reserved, also from the waiting list")
    void onlyScheduledReserved() {
        ServiceInstance first = slot("cut-1", NINE, NINE_THIRTY);
        ServiceInstance second = slot("cut-2", TEN, TEN_THIRTY);
        inventory.addServiceInstance(first, T1);
        inventory.addServiceInstance(second, T1);
        inventory.updateServiceInstance(first.cancel(T1));

        ReservationOutcome bob = inventory.makeReservation(cuts("r-1", T1, 1, BOB), T1);
        ReservationOutcome carol = inventory.makeReservation(cuts("r-2", T1, 1, CAROL), T1);

        assertThat(bob).isInstanceOfSatisfying(ReservationOutcome.Reserved.class, reserved ->
                assertThat(reserved.reservation().instances()).containsExactly(second.serialNumber()));
        assertThat(carol).isInstanceOf(ReservationOutcome.WaitListed.class);

        ServiceInstance third = slot("cut-3", ELEVEN, null);
        inventory.addServiceInstance(third, T2);
        assertThat(inventory.findReservation(new ReservationIdentifier("r-2"))).get()
                .satisfies(r -> assertThat(r.instances()).containsExactly(third.serialNumber()));
    }

    @Test
    @DisplayName("§8.9 a reserved delivery stays reserved while it is delivered")
    void reservedWhileExecuting() {
        ServiceInstance cut = slot("cut-1", NINE, NINE_THIRTY);
        inventory.addServiceInstance(cut, T1);
        inventory.makeReservation(cuts("r-1", T1, 1, BOB), T1);

        inventory.updateServiceInstance(cut.execute(NINE));

        assertThat(inventory.reservationStatus(cut.serialNumber())).isEqualTo(ReservationStatus.RESERVED);
        assertThat(inventory.numberReserved(CUT)).isEqualTo(1);
        assertThat(inventory.numberAvailable(CUT)).isZero();
    }

    // ---- the period queries (ServiceInventoryTest.PeriodQuery) ----

    private final ValidityPeriod nineToTen = ValidityPeriod.between(NINE, TEN);

    @Test
    @DisplayName("§8.6 the period query finds deliveries scheduled to overlap the period")
    void scheduledSlots() {
        ServiceInstance nine = slot("cut-1", NINE, NINE_THIRTY);
        ServiceInstance ten = slot("cut-2", TEN, TEN_THIRTY);
        ServiceInstance acrossNineThirty = slot("cut-3", Instant.parse("2027-03-01T09:15:00Z"),
                Instant.parse("2027-03-01T09:45:00Z"));
        ServiceInstance endsAtNine = slot("cut-4", Instant.parse("2027-03-01T08:30:00Z"), NINE);
        List.of(nine, ten, acrossNineThirty, endsAtNine).forEach(s -> inventory.addServiceInstance(s, T1));

        assertThat(inventory.serviceInstances(CUT, nineToTen)).containsExactly(nine, acrossNineThirty);
        assertThat(inventory.serviceInstances(CUT, ValidityPeriod.ALWAYS))
                .containsExactly(nine, ten, acrossNineThirty, endsAtNine);
        assertThat(inventory.serviceInstances(WIDGET.id(), nineToTen)).isEmpty();
    }

    @Test
    @DisplayName("§8.6 a delivery with one scheduled time is matched by that time")
    void oneSided() {
        ServiceInstance startsAtNine = slot("cut-1", NINE, null);
        ServiceInstance startsAtTen = slot("cut-2", TEN, null);
        ServiceInstance endsAtNineThirty = slot("cut-3", null, NINE_THIRTY);
        ServiceInstance endsAtTen = slot("cut-4", null, TEN);
        List.of(startsAtNine, startsAtTen, endsAtNineThirty, endsAtTen)
                .forEach(s -> inventory.addServiceInstance(s, T1));

        assertThat(inventory.serviceInstances(CUT, nineToTen)).containsExactly(startsAtNine, endsAtNineThirty);
    }

    @Test
    @DisplayName("§8.6 a walk-in is matched by when it was actually delivered")
    void walkIns() {
        ServiceInstance waiting = slot("walk-1", null, null);
        ServiceInstance underWay = slot("walk-2", null, null);
        ServiceInstance done = slot("walk-3", null, null);
        ServiceInstance doneEarlier = slot("walk-4", null, null);
        ServiceInstance stoppedAtOnce = slot("walk-5", null, null);
        List.of(waiting, underWay, done, doneEarlier, stoppedAtOnce)
                .forEach(s -> inventory.addServiceInstance(s, T1));
        inventory.updateServiceInstance(underWay.execute(Instant.parse("2027-03-01T08:00:00Z")));
        inventory.updateServiceInstance(done.execute(Instant.parse("2027-03-01T08:45:00Z"))
                .complete(Instant.parse("2027-03-01T09:15:00Z")));
        inventory.updateServiceInstance(doneEarlier.execute(Instant.parse("2027-03-01T08:00:00Z"))
                .complete(NINE));
        inventory.updateServiceInstance(stoppedAtOnce.execute(NINE_THIRTY).cancel(NINE_THIRTY));

        assertThat(inventory.serviceInstances(CUT, nineToTen)).containsExactly(underWay, done, stoppedAtOnce);
        assertThat(inventory.serviceInstances(CUT, ValidityPeriod.ALWAYS)).doesNotContain(waiting);
        assertThat(inventory.serviceInstances(CUT)).contains(waiting);
    }

    @Test
    @DisplayName("§8.7 the slots on sale are unreserved, scheduled and released")
    void available() {
        ServiceInstance nine = slot("cut-1", NINE, NINE_THIRTY);
        ServiceInstance nineThirty = slot("cut-2", NINE_THIRTY, TEN);
        ServiceInstance alsoNine = slot("cut-3", NINE, NINE_THIRTY);
        ServiceInstance ten = slot("cut-4", TEN, TEN_THIRTY);
        List.of(nine, nineThirty, alsoNine, ten).forEach(s -> inventory.addServiceInstance(s, T1));
        inventory.makeReservation(cuts("r-1", T1, 1, BOB), T1);
        inventory.updateServiceInstance(nineThirty.cancel(T1));

        assertThat(inventory.availableServiceInstances(CUT, nineToTen, T1)).containsExactly(alsoNine);
        assertThat(inventory.availableServiceInstances(CUT, ValidityPeriod.ALWAYS, T1))
                .containsExactly(alsoNine, ten);
        assertThat(inventory.availableServiceInstances(WIDGET.id(), ValidityPeriod.ALWAYS, T1)).isEmpty();
    }

    @Test
    @DisplayName("§8.6 the period query needs a product, a period and a time")
    void requiredArguments() {
        assertThatThrownBy(() -> inventory.serviceInstances(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.serviceInstances(CUT, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.availableServiceInstances(CUT, ValidityPeriod.ALWAYS, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.addServiceInstance(slot("cut-1", null, null), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.addServiceInstance(null, T1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.addServiceInventoryEntry(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.findServiceInstance(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.findServiceInventoryEntry(null))
                .isInstanceOf(NullPointerException.class);
    }

    // ---- capacity management (ServiceInventoryTest.CapacityManagement) ----

    private void stockSeats(Instant at) {
        inventory.addServiceInventoryEntry(new ServiceInventoryEntry(ECONOMY, yieldManager));
        for (int n = 1; n <= 80; n++) {
            ProductInstance seat = new ProductInstance(new SerialNumber("seat-" + n), ECONOMY_PRODUCT, null, null);
            inventory.addServiceInstance(ServiceInstance.schedule(ECONOMY, seat, DEPARTURE, ARRIVAL), at);
        }
    }

    private static ReservationRequest seats(String id, Instant received, int number) {
        return new ReservationRequest(new ReservationIdentifier(id), ECONOMY_PRODUCT.id(), received, number, BOB,
                List.of(BOB), null);
    }

    @Test
    @DisplayName("§8.7 the capacity manager withholds seats until close to departure")
    void withholdsSeats() {
        Instant twoMonthsOut = DEPARTURE.minus(Duration.ofDays(60));
        Instant twoWeeksOut = DEPARTURE.minus(Duration.ofDays(14));
        Instant fiveDaysOut = DEPARTURE.minus(Duration.ofDays(5));
        ValidityPeriod flight = ValidityPeriod.between(DEPARTURE, ARRIVAL);
        stockSeats(twoMonthsOut);

        assertThat(inventory.availableServiceInstances(ECONOMY_PRODUCT.id(), flight, twoMonthsOut)).hasSize(50);
        assertThat(inventory.availableServiceInstances(ECONOMY_PRODUCT.id(), flight, twoWeeksOut)).hasSize(70);
        assertThat(inventory.availableServiceInstances(ECONOMY_PRODUCT.id(), flight, fiveDaysOut)).hasSize(80);
        assertThat(inventory.numberAvailable(ECONOMY_PRODUCT.id())).isEqualTo(80);
    }

    @Test
    @DisplayName("§8.7 reservations take only released seats, asked at the reservation's time")
    void reservationsTakeReleasedSeats() {
        Instant twoMonthsOut = DEPARTURE.minus(Duration.ofDays(60));
        Instant twoWeeksOut = DEPARTURE.minus(Duration.ofDays(14));
        stockSeats(twoMonthsOut);

        ReservationOutcome early = inventory.makeReservation(seats("r-1", twoMonthsOut, 50), twoMonthsOut);
        ReservationOutcome late = inventory.makeReservation(seats("r-2", twoMonthsOut, 20), twoMonthsOut);

        assertThat(early).isInstanceOf(ReservationOutcome.Reserved.class);
        assertThat(late).isInstanceOf(ReservationOutcome.WaitListed.class);
        assertThat(inventory.numberAvailable(ECONOMY_PRODUCT.id())).isEqualTo(30);
        // The waiting list is tried again on the next event, now two weeks out, when 20 more seats are released.
        ProductInstance extra = new ProductInstance(new SerialNumber("seat-81"), ECONOMY_PRODUCT, null, null);
        inventory.addServiceInstance(ServiceInstance.schedule(ECONOMY, extra, DEPARTURE, ARRIVAL), twoWeeksOut);
        Reservation served = inventory.findReservation(new ReservationIdentifier("r-2")).orElseThrow();
        assertThat(served.dateActioned()).isEqualTo(twoWeeksOut);
        assertThat(served.instances()).containsExactlyInAnyOrderElementsOf(HELD_TO_21_DAYS);
    }

    @Test
    @DisplayName("§8.7 a waiting request is served by what is released when it is actioned")
    void askedWhenActioned() {
        Instant twoMonthsOut = DEPARTURE.minus(Duration.ofDays(60));
        Instant twoWeeksOut = DEPARTURE.minus(Duration.ofDays(14));
        stockSeats(twoMonthsOut);
        inventory.makeReservation(seats("r-1", twoMonthsOut, 50), twoMonthsOut);
        ReservationOutcome late = inventory.makeReservation(seats("r-2", twoWeeksOut, 21), twoWeeksOut);
        assertThat(late).isInstanceOf(ReservationOutcome.WaitListed.class);

        // Recorded late: the seat arrived two months out, but the request can't be actioned before two weeks out.
        ProductInstance extra = new ProductInstance(new SerialNumber("seat-81"), ECONOMY_PRODUCT, null, null);
        inventory.addServiceInstance(ServiceInstance.schedule(ECONOMY, extra, DEPARTURE, ARRIVAL), twoMonthsOut);

        Reservation served = inventory.findReservation(new ReservationIdentifier("r-2")).orElseThrow();
        assertThat(served.dateActioned()).isEqualTo(twoWeeksOut);
        assertThat(served.instances()).hasSize(21).containsAll(HELD_TO_21_DAYS).contains(extra.serialNumber());
    }

    @Test
    @DisplayName("§8.7 without a capacity manager every scheduled delivery is released")
    void noManager() {
        inventory.addServiceInstance(slot("cut-1", NINE, NINE_THIRTY), T1);
        assertThat(inventory.availableServiceInstances(CUT, ValidityPeriod.ALWAYS, T1)).hasSize(1);
    }

    // ---- storing services: round trips and capacity managers by name ----

    @Test
    @DisplayName("a service entry and its deliveries survive the database with every field")
    void everyFieldSurvivesTheDatabase() {
        ServiceType tours = new ServiceType(type("tour", "City tour", "15.00"), ValidityPeriod.between(T1, ELEVEN));
        ServiceInventoryEntry entry = new ServiceInventoryEntry(tours, OVER_18, ADULTS, releaseAll);
        inventory.addServiceInventoryEntry(entry);
        ProductInstance priced = new ProductInstance(new SerialNumber("tour-1"), tours.type(), null,
                tours.type().prices().getFirst());
        ServiceInstance tour = ServiceInstance.schedule(tours, priced, NINE, TEN);
        inventory.addServiceInstance(tour, T1);
        ServiceInstance underWay = tour.execute(Instant.parse("2027-03-01T09:05:00.123456789Z"));
        inventory.updateServiceInstance(underWay);

        ServiceInventoryEntry entryBack = inventory.findServiceInventoryEntry(tours.id()).orElseThrow();
        assertSameFields(entryBack, entry);
        assertThat(entryBack.capacityManager()).isSameAs(releaseAll);
        assertSameFields(inventory.findInventoryEntry(tours.id()).orElseThrow(), entry.entry());
        assertSameFields(inventory.findServiceInstance(tour.serialNumber()).orElseThrow(), underWay);
        assertSameFields(inventory.serviceInstances(tours.id()), List.of(underWay));
        assertSameFields(inventory.productInstances(tours.id()), List.of(priced));
    }

    @Test
    @DisplayName("a delivery keeps the version of its service type it was given, whatever the entry's")
    void aDeliveryKeepsItsOwnServiceType() {
        ServiceType offeredFromT1 = new ServiceType(HAIRCUT_PRODUCT, ValidityPeriod.from(T1));
        inventory.addServiceInventoryEntry(new ServiceInventoryEntry(HAIRCUT));
        ServiceInstance cut = ServiceInstance.schedule(offeredFromT1, instance(HAIRCUT_PRODUCT, "cut-1"), NINE, TEN);
        inventory.addServiceInstance(cut, T1);

        assertSameFields(inventory.findServiceInstance(cut.serialNumber()).orElseThrow(), cut);
        assertSameFields(inventory.findServiceInventoryEntry(CUT).orElseThrow().serviceType(), HAIRCUT);
    }

    @Test
    @DisplayName("an entry whose capacity manager isn't one of the app's beans is refused")
    void unregisteredCapacityManagerRefused() {
        CapacityManager stranger = (delivery, at) -> true;

        assertThatThrownBy(() -> inventory.addServiceInventoryEntry(new ServiceInventoryEntry(HAIRCUT, stranger)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("capacity manager");
        assertThat(inventory.findInventoryEntry(CUT)).isEmpty();

        inventory.addServiceInventoryEntry(new ServiceInventoryEntry(HAIRCUT, releaseAll));
        assertThat(inventory.findServiceInventoryEntry(CUT).orElseThrow().capacityManager()).isSameAs(releaseAll);
        inventory.addServiceInventoryEntry(new ServiceInventoryEntry(HAIRCUT));
        assertThat(inventory.findServiceInventoryEntry(CUT).orElseThrow().capacityManager()).isNull();
    }

    @Test
    @DisplayName("a stored capacity manager no longer registered can't be read")
    void capacityManagerNoLongerRegistered() {
        inventory.addServiceInventoryEntry(new ServiceInventoryEntry(HAIRCUT, releaseAll));
        inventory.addServiceInstance(slot("cut-1", NINE, NINE_THIRTY), T1);
        entityManager.getEntityManager()
                .createNativeQuery("update inventory_entry set capacity_manager = 'retiredManager'")
                .executeUpdate();
        entityManager.clear();

        assertThatThrownBy(() -> inventory.findServiceInventoryEntry(CUT))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("retiredManager");
        assertThatThrownBy(() -> inventory.availableServiceInstances(CUT, ValidityPeriod.ALWAYS, T1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("retiredManager");
        // Reading the plain entry or the deliveries doesn't need the capacity manager.
        assertThat(inventory.findInventoryEntry(CUT)).isPresent();
        assertThat(inventory.serviceInstances(CUT)).hasSize(1);
    }

    @Test
    @DisplayName("goods are counted and reserved as before beside services")
    void goodsBesideServices() {
        InventoryFixtures.stock(inventory, WIDGET, 1, 3, T1);
        inventory.addServiceInstance(slot("cut-1", NINE, NINE_THIRTY), T1);

        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(3);
        assertThat(inventory.numberAvailable(CUT)).isEqualTo(1);
        assertThat(inventory.numberAvailable(new ProductIdentifier("unknown"))).isZero();
        assertThat(inventory.makeReservation(new ReservationRequest(new ReservationIdentifier("w-1"), WIDGET.id(),
                T1, 2, BOB, List.of(BOB), null), T1)).isInstanceOf(ReservationOutcome.Reserved.class);
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(1);
        assertThat(inventory.findServiceInstance(new SerialNumber("widget-1"))).isEmpty();
    }
}
