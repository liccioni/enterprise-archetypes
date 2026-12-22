package dev.archetypes.example.spring.inventory;

import static dev.archetypes.example.spring.inventory.InventoryFixtures.BOB;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.CAROL;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T1;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T2;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T3;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T4;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.WIDGET;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.WINE;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.instance;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.stock;
import static dev.archetypes.example.spring.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.RuleViolationException;
import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.Reloading;
import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.inventory.Inventory;
import dev.archetypes.inventory.InventoryEntry;
import dev.archetypes.inventory.Reservation;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.inventory.ReservationOutcome;
import dev.archetypes.inventory.ReservationRequest;
import dev.archetypes.inventory.ReservationStatus;
import dev.archetypes.inventory.RestockPolicy;
import dev.archetypes.inventory.ServiceInventoryEntry;
import dev.archetypes.partyrelationship.PartyRoleIdentifier;
import dev.archetypes.partyrelationship.PartySummary;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductInstance;
import dev.archetypes.product.ProductType;
import dev.archetypes.product.SerialNumber;
import dev.archetypes.product.ServiceInstance;
import dev.archetypes.product.ServiceType;
import dev.archetypes.rule.Operator;
import dev.archetypes.rule.Rule;
import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * The goods cases of the library's {@code InventoryTest} and {@code ReservationTest}, against the database: every
 * call goes through {@link Reloading}, so each one reads what the previous ones left in the tables. Plus round trips
 * and the service operations this phase doesn't support.
 */
@DataJpaTest
@Import({JpaInventory.class, CurrencyRegistry.class})
class JpaInventoryTest {

    @Autowired
    Inventory jpaInventory;

    @Autowired
    TestEntityManager entityManager;

    private Inventory inventory;

    @BeforeEach
    void reloadEveryCall() {
        inventory = Reloading.everyCall(Inventory.class, jpaInventory, entityManager);
    }

    // ---- entries and stock (InventoryTest) ----


    private static final RuleSet ADULTS = RuleSet.of("adults", Rule.builder("adult").proposition("adult").build());


    @Test
    @DisplayName("§8.4 an entry holds the instances of one product type")
    void entryHoldsInstances() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET, null, null));
        List<ProductInstance> later = stock(inventory, WIDGET, 11, 10, T2);
        List<ProductInstance> earlier = stock(inventory, WIDGET, 1, 10, T1);
        stock(inventory, WINE, 1, 3, T1);

        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(20);
        assertThat(inventory.numberReserved(WIDGET.id())).isZero();
        assertThat(inventory.productInstances(WIDGET.id()))
                .containsExactlyElementsOf(concat(earlier, later));
        assertThat(inventory.productInstances(WINE.id())).hasSize(3);
        assertThat(inventory.productTypes()).containsExactly(WIDGET, WINE);
        assertThat(inventory.productInstances(new ProductIdentifier("unknown"))).isEmpty();
        assertThat(inventory.numberAvailable(new ProductIdentifier("unknown"))).isZero();
    }

    @Test
    @DisplayName("§8.4 adding an instance of an unknown type creates its entry")
    void unknownTypeCreatesEntry() {
        assertThat(inventory.findInventoryEntry(WIDGET.id())).isEmpty();
        inventory.addProductInstance(instance(WIDGET, "w-1"), T1);
        assertThat(inventory.findInventoryEntry(WIDGET.id())).contains(new InventoryEntry(WIDGET, null, null));
        assertThat(inventory.productTypes()).containsExactly(WIDGET);
    }

    @Test
    @DisplayName("§8.4 adding an entry again replaces its policies and keeps its stock")
    void entryReplaced() {
        stock(inventory, WINE, 1, 2, T1);
        InventoryEntry adultsOnly = new InventoryEntry(WINE, ADULTS, null);
        inventory.addInventoryEntry(adultsOnly);
        assertThat(inventory.findInventoryEntry(WINE.id())).contains(adultsOnly);
        assertThat(inventory.numberAvailable(WINE.id())).isEqualTo(2);
    }

    @Test
    @DisplayName("§8.9 instances in stock need serial numbers")
    void serialNumbersNeeded() {
        assertThatThrownBy(() -> inventory.addProductInstance(new ProductInstance(null, WIDGET, null, null), T1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("serial number");
        inventory.addProductInstance(instance(WIDGET, "w-1"), T1);
        assertThatThrownBy(() -> inventory.addProductInstance(instance(WINE, "w-1"), T2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("w-1");
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(1);
        assertThat(inventory.findInventoryEntry(WINE.id())).isEmpty();
    }

    @Test
    @DisplayName("§8.4 selling removes the instance")
    void sellingRemoves() {
        stock(inventory, WIDGET, 1, 20, T1);
        inventory.removeProductInstance(new SerialNumber("widget-7"));
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(19);
        assertThat(inventory.productInstances(WIDGET.id())).doesNotContain(instance(WIDGET, "widget-7"));
        assertThatThrownBy(() -> inventory.removeProductInstance(new SerialNumber("widget-7")))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("widget-7");
    }

    @Test
    @DisplayName("§8.4 an entry holding stock can't be removed")
    void entryWithStockKept() {
        stock(inventory, WIDGET, 1, 1, T1);
        assertThatThrownBy(() -> inventory.removeInventoryEntry(WIDGET.id()))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§8.4");
        assertThat(inventory.findInventoryEntry(WIDGET.id())).isPresent();

        inventory.removeProductInstance(new SerialNumber("widget-1"));
        inventory.removeInventoryEntry(WIDGET.id());
        assertThat(inventory.findInventoryEntry(WIDGET.id())).isEmpty();
        assertThat(inventory.productTypes()).isEmpty();
        assertThatThrownBy(() -> inventory.removeInventoryEntry(WIDGET.id()))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§8.4 an entry needs a product type")
    void nullsRefused() {
        assertThatThrownBy(() -> new InventoryEntry(null, null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("type");
        assertThatThrownBy(() -> inventory.addProductInstance(instance(WIDGET, "w-1"), null))
                .isInstanceOf(NullPointerException.class).hasMessage("at");
        assertThatThrownBy(() -> inventory.addInventoryEntry(null)).isInstanceOf(NullPointerException.class);
    }

    private static List<ProductInstance> concat(List<ProductInstance> first, List<ProductInstance> second) {
        return java.util.stream.Stream.concat(first.stream(), second.stream()).toList();
    }

    // ---- reservations (ReservationTest) ----


    private static final RuleSet OVER_18 = RuleSet.of("over18", Rule.builder("adult")
            .variable("age").variable("adultAge").operator(Operator.GREATER_THAN_OR_EQUAL_TO).build());

    private static final RuleSet NOT_WITHIN_A_DAY = RuleSet.of("noLateCancellation", Rule.builder("beforeDeadline")
            .variable("cancelledAt").variable("cancellationDeadline").operator(Operator.LESS_THAN).build());


    private static ReservationRequest request(String id, ProductType type, Instant received, int number,
            PartySummary requester, RuleContext context) {
        return new ReservationRequest(new ReservationIdentifier(id), type.id(), received, number, requester,
                List.of(requester), context);
    }

    private static ReservationRequest widgets(String id, Instant received, int number, PartySummary requester) {
        return request(id, WIDGET, received, number, requester, null);
    }

    private static RuleContext aged(int age) {
        return RuleContext.named("customer")
                .withVariable("age", BigDecimal.valueOf(age))
                .withVariable("adultAge", BigDecimal.valueOf(18));
    }

    private static RuleContext cancelling(Instant at, Instant deadline) {
        return RuleContext.named("cancellation")
                .withDateVariable("cancelledAt", at)
                .withDateVariable("cancellationDeadline", deadline);
    }

    private static List<SerialNumber> serials(int first, int count) {
        return IntStream.range(first, first + count).mapToObj(n -> new SerialNumber("widget-" + n)).toList();
    }

    private Reservation reserved(ReservationOutcome outcome) {
        assertThat(outcome).isInstanceOf(ReservationOutcome.Reserved.class);
        return ((ReservationOutcome.Reserved) outcome).reservation();
    }

    private Reservation bobReservesTwelve() {
        stock(inventory, WIDGET, 1, 20, T1);
        return reserved(inventory.makeReservation(widgets("bob-1", T2, 12, BOB), T2));
    }

    @Test
    @DisplayName("§8.9 a reservation holds available instances for its receivers")
    void reservationHoldsInstances() {
        Reservation bob = bobReservesTwelve();

        assertThat(bob.id()).isEqualTo(new ReservationIdentifier("bob-1"));
        assertThat(bob.instances()).containsExactlyElementsOf(serials(1, 12));
        assertThat(bob.dateActioned()).isEqualTo(T2);
        assertThat(bob.request().receivers()).containsExactly(BOB);
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(8);
        assertThat(inventory.numberReserved(WIDGET.id())).isEqualTo(12);
        assertThat(inventory.reservationStatus(new SerialNumber("widget-12"))).isEqualTo(ReservationStatus.RESERVED);
        assertThat(inventory.reservationStatus(new SerialNumber("widget-13"))).isEqualTo(ReservationStatus.AVAILABLE);
        assertThat(inventory.productInstances(WIDGET.id())).hasSize(20);
        assertThatThrownBy(() -> inventory.reservationStatus(new SerialNumber("nope")))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§8.9 a request that can't be met waits")
    void unmetRequestWaits() {
        bobReservesTwelve();
        ReservationRequest carol = widgets("carol-1", T3, 10, CAROL);

        ReservationOutcome outcome = inventory.makeReservation(carol, T3);

        assertThat(outcome).isEqualTo(new ReservationOutcome.WaitListed(carol));
        assertThat(inventory.waitingList()).containsExactly(carol);
        assertThat(inventory.findReservation(carol.id())).isEmpty();
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(8);
        assertThat(inventory.numberReserved(WIDGET.id())).isEqualTo(12);
    }

    @Test
    @DisplayName("§8.9 the waiting list is served in arrival order")
    void waitingListInArrivalOrder() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        ReservationRequest five = widgets("five", T1, 5, BOB);
        ReservationRequest three = widgets("three", T2, 3, CAROL);
        assertThat(inventory.makeReservation(five, T1)).isInstanceOf(ReservationOutcome.WaitListed.class);
        assertThat(inventory.makeReservation(three, T2)).isInstanceOf(ReservationOutcome.WaitListed.class);

        stock(inventory, WIDGET, 1, 3, T3);
        assertThat(inventory.waitingList()).containsExactly(five, three);
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(3);

        // A newcomer that could be met waits behind the earlier requests.
        ReservationRequest one = widgets("one", T3, 1, BOB);
        assertThat(inventory.makeReservation(one, T3)).isEqualTo(new ReservationOutcome.WaitListed(one));
        assertThat(inventory.waitingList()).containsExactly(five, three, one);

        stock(inventory, WIDGET, 4, 2, T4);
        Reservation served = inventory.findReservation(five.id()).orElseThrow();
        assertThat(served.dateActioned()).isEqualTo(T4).isAfter(five.dateReceived());
        assertThat(served.instances()).containsExactlyElementsOf(serials(1, 5));
        assertThat(inventory.waitingList()).containsExactly(three, one);
        assertThat(inventory.numberAvailable(WIDGET.id())).isZero();
        assertThat(inventory.numberReserved(WIDGET.id())).isEqualTo(5);
    }

    @Test
    @DisplayName("§8.8 the availability policy can refuse")
    void availabilityPolicyRefuses() {
        inventory.addInventoryEntry(new InventoryEntry(WINE, OVER_18, null));
        stock(inventory, WINE, 1, 2, T1);

        assertThatThrownBy(() -> inventory.makeReservation(request("teen", WINE, T2, 1, BOB, aged(17)), T2))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§8.8");
        assertThat(inventory.waitingList()).isEmpty();
        assertThat(inventory.numberAvailable(WINE.id())).isEqualTo(2);

        assertThat(inventory.makeReservation(request("adult", WINE, T2, 1, BOB, aged(30)), T2))
                .isInstanceOf(ReservationOutcome.Reserved.class);

        assertThatThrownBy(() -> inventory.makeReservation(request("unknown", WINE, T2, 1, BOB, null), T2))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("age");
        assertThat(inventory.numberAvailable(WINE.id())).isEqualTo(1);
    }

    @Test
    @DisplayName("§8.9 cancelling releases the instances and serves the waiting list")
    void cancellingServesWaitingList() {
        Reservation bob = bobReservesTwelve();
        ReservationRequest carol = widgets("carol-1", T3, 10, CAROL);
        inventory.makeReservation(carol, T3);

        assertThat(inventory.cancelReservation(bob.id(), null, T4)).isTrue();

        assertThat(inventory.findReservation(bob.id())).isEmpty();
        Reservation served = inventory.findReservation(carol.id()).orElseThrow();
        assertThat(served.dateActioned()).isEqualTo(T4);
        assertThat(served.instances()).containsExactlyElementsOf(serials(1, 10));
        assertThat(inventory.waitingList()).isEmpty();
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(10);
        assertThat(inventory.numberReserved(WIDGET.id())).isEqualTo(10);

        assertThat(inventory.cancelReservation(carol.id(), null, T4)).isTrue();
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(20);
        assertThatThrownBy(() -> inventory.cancelReservation(carol.id(), null, T4))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§8.9 cancelling serves several waiting requests in arrival order")
    void cancellingServesInArrivalOrder() {
        Reservation bob = bobReservesTwelve();
        ReservationRequest first = widgets("a", T3, 15, CAROL);
        ReservationRequest second = widgets("b", T3.plusSeconds(1), 5, CAROL);
        inventory.makeReservation(first, T3);
        inventory.makeReservation(second, T3.plusSeconds(1));
        assertThat(inventory.waitingList()).containsExactly(first, second);

        inventory.cancelReservation(bob.id(), null, T4);

        assertThat(inventory.findReservation(first.id()).orElseThrow().instances()).hasSize(15);
        assertThat(inventory.findReservation(second.id()).orElseThrow().instances()).hasSize(5);
        assertThat(inventory.numberAvailable(WIDGET.id())).isZero();
    }

    @Test
    @DisplayName("§8.9 freed stock that meets a later request but not the first serves neither")
    void freedStockServesNobodyOutOfTurn() {
        Reservation bob = bobReservesTwelve();
        inventory.makeReservation(widgets("a", T3, 25, CAROL), T3);
        inventory.makeReservation(widgets("b", T3.plusSeconds(1), 5, CAROL), T3.plusSeconds(1));

        inventory.cancelReservation(bob.id(), null, T4);

        assertThat(inventory.waitingList()).hasSize(2);
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(20);
    }

    @Test
    @DisplayName("§8.9 two requests for the last items: the first gets them, the second waits")
    void lastItemsGoToTheFirst() {
        Reservation bob = bobReservesTwelve();
        Reservation first = reserved(inventory.makeReservation(widgets("a", T3, 8, CAROL), T3));
        ReservationOutcome second = inventory.makeReservation(widgets("b", T3, 8, BOB), T3);

        assertThat(second).isInstanceOf(ReservationOutcome.WaitListed.class);
        assertThat(first.instances()).doesNotContainAnyElementsOf(bob.instances());
        assertThat(inventory.numberAvailable(WIDGET.id())).isZero();
        assertThat(inventory.numberReserved(WIDGET.id())).isEqualTo(20);
    }

    @Test
    @DisplayName("§8.9 a waiting request can be withdrawn, letting the next one through")
    void withdrawWaitingRequest() {
        bobReservesTwelve();
        ReservationRequest big = widgets("big", T3, 100, CAROL);
        ReservationRequest small = widgets("small", T3.plusSeconds(1), 1, BOB);
        inventory.makeReservation(big, T3);
        assertThat(inventory.makeReservation(small, T3.plusSeconds(1)))
                .isInstanceOf(ReservationOutcome.WaitListed.class);

        assertThat(inventory.cancelReservation(big.id(), null, T4)).isTrue();

        assertThat(inventory.waitingList()).isEmpty();
        assertThat(inventory.findReservation(small.id()).orElseThrow().dateActioned()).isEqualTo(T4);
        assertThat(inventory.findReservation(big.id())).isEmpty();
    }

    @Test
    @DisplayName("§8.9 reservation identifiers are never reused, and cancelling can't predate the reservation")
    void identifiersAndTimes() {
        Reservation bob = bobReservesTwelve();
        assertThatThrownBy(() -> inventory.cancelReservation(bob.id(), null, T1))
                .isInstanceOf(IllegalArgumentException.class);

        inventory.fulfilReservation(bob.id());
        assertThatThrownBy(() -> inventory.makeReservation(widgets("bob-1", T3, 1, BOB), T3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("bob-1");
    }

    @Test
    @DisplayName("§8.9 the cancellation policy can forbid cancelling")
    void cancellationPolicyForbids() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET, null, NOT_WITHIN_A_DAY));
        Reservation bob = bobReservesTwelve();
        assertThat(bob.cancellationPolicy()).isEqualTo(NOT_WITHIN_A_DAY);
        Instant deadline = T4.minus(Duration.ofDays(1));

        assertThat(inventory.cancelReservation(bob.id(), cancelling(deadline.plusSeconds(1), deadline), T4))
                .isFalse();
        assertThat(inventory.findReservation(bob.id())).contains(bob);
        assertThat(inventory.numberReserved(WIDGET.id())).isEqualTo(12);

        assertThatThrownBy(() -> inventory.cancelReservation(bob.id(), null, T4))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("cancelledAt");

        assertThat(inventory.cancelReservation(bob.id(), cancelling(deadline.minusSeconds(1), deadline), T4))
                .isTrue();
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(20);
    }

    @Test
    @DisplayName("§8.9 a policy changed later doesn't apply to reservations already made")
    void policyCopiedAtReservation() {
        Reservation bob = bobReservesTwelve();
        inventory.addInventoryEntry(new InventoryEntry(WIDGET, null, NOT_WITHIN_A_DAY));
        assertThat(bob.cancellationPolicy()).isNull();
        assertThat(inventory.cancelReservation(bob.id(), null, T3)).isTrue();
    }

    @Test
    @DisplayName("§8.9 a reserved instance can't be sold from under its reservation")
    void reservedInstanceKept() {
        Reservation bob = bobReservesTwelve();

        assertThatThrownBy(() -> inventory.removeProductInstance(new SerialNumber("widget-3")))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§8.9");
        assertThat(inventory.numberReserved(WIDGET.id())).isEqualTo(12);
        inventory.removeProductInstance(new SerialNumber("widget-13"));
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(7);

        inventory.fulfilReservation(bob.id());

        assertThat(inventory.findReservation(bob.id())).isEmpty();
        assertThat(inventory.numberReserved(WIDGET.id())).isZero();
        assertThat(inventory.numberAvailable(WIDGET.id())).isEqualTo(7);
        assertThat(inventory.productInstances(WIDGET.id())).hasSize(7);
        assertThatThrownBy(() -> inventory.reservationStatus(new SerialNumber("widget-1")))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> inventory.cancelReservation(bob.id(), null, T3))
                .isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> inventory.fulfilReservation(bob.id()))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("§8.4 an entry with reservations waiting can't be removed")
    void entryWithWaitingRequestsKept() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        inventory.makeReservation(widgets("bob-1", T1, 1, BOB), T1);
        assertThatThrownBy(() -> inventory.removeInventoryEntry(WIDGET.id()))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageStartingWith("§8.4");
    }

    @Test
    @DisplayName("§8.9 reservations are found by identifier, or by date received and requester")
    void findsReservations() {
        stock(inventory, WIDGET, 1, 20, T1);
        Reservation bobFirst = reserved(inventory.makeReservation(widgets("bob-1", T1, 2, BOB), T1));
        Reservation carol = reserved(inventory.makeReservation(widgets("carol-1", T2, 2, CAROL), T2));
        Reservation bobSecond = reserved(inventory.makeReservation(widgets("bob-2", T3, 2, BOB), T3));
        inventory.makeReservation(widgets("bob-3", T3, 50, BOB), T3);

        assertThat(inventory.findReservation(new ReservationIdentifier("carol-1"))).contains(carol);
        assertThat(inventory.findReservation(new ReservationIdentifier("bob-3"))).isEmpty();
        assertThat(inventory.findReservations(ValidityPeriod.ALWAYS, "bob jones")).containsExactly(bobFirst, bobSecond);
        assertThat(inventory.findReservations(ValidityPeriod.between(T1, T3), null)).containsExactly(bobFirst, carol);
        assertThat(inventory.findReservations(ValidityPeriod.from(T2), "Bob Jones")).containsExactly(bobSecond);
        assertThat(inventory.findReservations(ValidityPeriod.ALWAYS, "Nobody")).isEmpty();
    }

    @Test
    @DisplayName("§8.9 a request needs receivers, a positive number and a fresh identifier")
    void malformedRequests() {
        ReservationIdentifier id = new ReservationIdentifier("r-1");
        ProductIdentifier widget = WIDGET.id();
        assertThatThrownBy(() -> new ReservationRequest(id, widget, T1, 1, BOB, List.of(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("receiver");
        assertThatThrownBy(() -> new ReservationRequest(id, widget, T1, 0, BOB, List.of(BOB), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("numberRequested");
        assertThatThrownBy(() -> new ReservationRequest(id, widget, T1, 1, null, List.of(BOB), null))
                .isInstanceOf(NullPointerException.class).hasMessage("requester");
        assertThatThrownBy(() -> new ReservationRequest(id, widget, T1, 1, BOB, null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("receivers");
        assertThatThrownBy(() -> new ReservationIdentifier("not valid"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(ReservationIdentifier.random()).isNotEqualTo(ReservationIdentifier.random());
        ReservationRequest forOthers = new ReservationRequest(id, widget, T1, 1, BOB, List.of(BOB, CAROL), null);
        assertThat(forOthers.receivers()).containsExactly(BOB, CAROL);

        bobReservesTwelve();
        assertThatThrownBy(() -> inventory.makeReservation(widgets("bob-1", T3, 1, BOB), T3))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("bob-1");
        inventory.makeReservation(widgets("carol-1", T3, 100, CAROL), T3);
        assertThatThrownBy(() -> inventory.makeReservation(widgets("carol-1", T3, 1, CAROL), T3))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("carol-1");
        assertThatThrownBy(() -> inventory.makeReservation(widgets("early", T3, 1, BOB), T2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> inventory.makeReservation(request("wine", WINE, T3, 1, BOB, null), T3))
                .isInstanceOf(NoSuchElementException.class).hasMessageContaining("wine");
    }



    @Test
    @DisplayName("§8.9 the waiting list is ordered by date received, even when requests are made out of order")
    void waitingListByDateReceived() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        ReservationRequest late = widgets("late", T3, 1, BOB);
        ReservationRequest early = widgets("early", T2, 1, CAROL);
        inventory.makeReservation(late, T3);
        inventory.makeReservation(early, T3);

        assertThat(inventory.waitingList()).containsExactly(early, late);

        stock(inventory, WIDGET, 1, 1, T4);
        assertThat(inventory.findReservation(early.id())).isPresent();
        assertThat(inventory.waitingList()).containsExactly(late);
    }

    @Test
    @DisplayName("§8.9 stock recorded as arriving before a waiting request was received is reserved when it was")
    void neverActionedBeforeReceived() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        ReservationRequest waiting = widgets("w-1", T3, 1, BOB);
        inventory.makeReservation(waiting, T3);

        stock(inventory, WIDGET, 1, 1, T2);

        assertThat(inventory.findReservation(waiting.id()).orElseThrow().dateActioned()).isEqualTo(T3);
    }

    // ---- round trips and what this phase leaves out ----

    @Test
    void everyFieldSurvivesTheDatabase() {
        RestockPolicy restock = new RestockPolicy(ADULTS, RuleContext.named("levels")
                .withVariable("reorderLevel", new BigDecimal("10.0")));
        InventoryEntry full = new InventoryEntry(WINE, OVER_18, NOT_WITHIN_A_DAY, restock);
        inventory.addInventoryEntry(full);
        ProductInstance sold = new ProductInstance(new SerialNumber("wine-1"), WINE, null, WINE.prices().getFirst());
        inventory.addProductInstance(sold, T1);
        inventory.addProductInstance(instance(WINE, "wine-2"), T1);
        PartySummary dave = new PartySummary(null, new PartyRoleIdentifier("buyer"),
                "Dave Brown", "3 Mill Lane, York", "+44 1904 000000", "dave@example.com");
        RuleContext context = aged(30).withProposition("member", true).withDateVariable("today", T2);
        ReservationRequest request = new ReservationRequest(new ReservationIdentifier("dave-1"), WINE.id(), T2, 2,
                dave, List.of(dave, BOB), context);

        Reservation made = reserved(inventory.makeReservation(request, T3));

        InventoryEntry entryBack = inventory.findInventoryEntry(WINE.id()).orElseThrow();
        assertThat(entryBack).isEqualTo(full);
        assertSameFields(entryBack, full);
        assertSameFields(
                inventory.productInstances(WINE.id()), List.of(sold, instance(WINE, "wine-2")));
        Reservation back = inventory.findReservation(request.id()).orElseThrow();
        assertSameFields(back, made);
        assertThat(back.dateActioned()).isEqualTo(T3);
        assertThat(back.cancellationPolicy()).isEqualTo(NOT_WITHIN_A_DAY);
        assertSameFields(back.request(), request);
    }

    @Test
    @DisplayName("a waiting request survives the database with every field")
    void aWaitingRequestSurvivesTheDatabase() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        ReservationRequest request = request("w-1", WIDGET, T2, 3, BOB, aged(40));

        inventory.makeReservation(request, T2);

        assertSameFields(inventory.waitingList(), List.of(request));
    }

    @Test
    @DisplayName("services aren't stored in this phase (Decision 8)")
    void servicesAreNotSupported() {
        ProductType tour = InventoryFixtures.type("tour", "City tour", "20.00");
        ServiceType tours = new ServiceType(tour);
        ServiceInstance slot = ServiceInstance.schedule(tours, instance(tour, "tour-1"), T2, T3);

        assertThatThrownBy(() -> inventory.addServiceInventoryEntry(new ServiceInventoryEntry(tours)))
                .isInstanceOf(UnsupportedOperationException.class).hasMessageContaining("Decision 8");
        assertThatThrownBy(() -> inventory.addServiceInstance(slot, T1))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> inventory.updateServiceInstance(slot))
                .isInstanceOf(UnsupportedOperationException.class);
        stock(inventory, WIDGET, 1, 1, T1);
        assertThat(inventory.findServiceInventoryEntry(WIDGET.id())).isEmpty();
        assertThat(inventory.findServiceInstance(new SerialNumber("widget-1"))).isEmpty();
        assertThat(inventory.serviceInstances(WIDGET.id())).isEmpty();
        assertThat(inventory.serviceInstances(WIDGET.id(), ValidityPeriod.ALWAYS)).isEmpty();
        assertThat(inventory.availableServiceInstances(WIDGET.id(), ValidityPeriod.ALWAYS, T1)).isEmpty();
        assertThatThrownBy(() -> inventory.findServiceInventoryEntry(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.findServiceInstance(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.serviceInstances(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.serviceInstances(WIDGET.id(), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.availableServiceInstances(WIDGET.id(), ValidityPeriod.ALWAYS, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§8.9 a request still waiting can't be fulfilled")
    void aWaitingRequestCantBeFulfilled() {
        inventory.addInventoryEntry(new InventoryEntry(WIDGET));
        inventory.makeReservation(widgets("w-1", T1, 1, BOB), T1);

        assertThatThrownBy(() -> inventory.fulfilReservation(new ReservationIdentifier("w-1")))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("w-1");
        assertThat(inventory.waitingList()).hasSize(1);
    }

    @Test
    void rejectsNullArguments() {
        assertThatThrownBy(() -> inventory.addProductInstance(null, T1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.removeInventoryEntry(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.findInventoryEntry(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.removeProductInstance(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.productInstances(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.numberAvailable(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.numberReserved(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.makeReservation(null, T1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.makeReservation(widgets("r", T1, 1, BOB), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.cancelReservation(null, null, T1)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.cancelReservation(new ReservationIdentifier("r"), null, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.fulfilReservation(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.findReservation(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.findReservations(null, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.reservationStatus(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> inventory.purchaseOrders(null)).isInstanceOf(NullPointerException.class);
    }
}
