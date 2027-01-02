package dev.archetypes.example.spring.inventory;

import static dev.archetypes.example.spring.inventory.InventoryFixtures.BOB;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.T1;
import static dev.archetypes.example.spring.inventory.InventoryFixtures.instance;
import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.inventory.InventoryEntry;
import dev.archetypes.inventory.ReservationIdentifier;
import dev.archetypes.inventory.ReservationOutcome;
import dev.archetypes.inventory.ReservationRequest;
import dev.archetypes.product.ProductType;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Requests arriving together (#138) never hold the same stocked instance: each instance goes to one reservation. */
@SpringBootTest
class JpaInventoryConcurrencyTest {

    @Autowired
    JpaInventory inventory;

    @Test
    void simultaneousReservationsNeverShareAnInstance() throws Exception {
        String id = "c-" + UUID.randomUUID().toString().substring(0, 8);
        ProductType type = InventoryFixtures.type(id, "Contended", "1.00");
        inventory.addInventoryEntry(new InventoryEntry(type, null, null));
        int stocked = 2;
        for (int i = 0; i < stocked; i++) {
            inventory.addProductInstance(instance(type, id + "-" + i), T1);
        }
        int callers = 8;
        CyclicBarrier start = new CyclicBarrier(callers);
        List<Callable<Boolean>> reservations = new ArrayList<>();
        for (int i = 0; i < callers; i++) {
            ReservationIdentifier request = new ReservationIdentifier(id + "-r" + i);
            reservations.add(() -> {
                start.await();
                try {
                    return inventory.makeReservation(new ReservationRequest(request, type.id(), T1, 1, BOB,
                            List.of(BOB), null), Instant.now()) instanceof ReservationOutcome.Reserved;
                } catch (RuntimeException lostTheRace) {
                    return false; // a losing writer may be refused, but must never also hold an instance
                }
            });
        }
        int reserved = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(callers)) {
            for (Future<Boolean> done : pool.invokeAll(reservations)) {
                reserved += done.get() ? 1 : 0;
            }
        }
        // two reservations claiming one instance would both report Reserved while the table shows one instance held
        assertThat(inventory.numberReserved(type.id())).isEqualTo(reserved).isEqualTo(stocked);
    }
}
