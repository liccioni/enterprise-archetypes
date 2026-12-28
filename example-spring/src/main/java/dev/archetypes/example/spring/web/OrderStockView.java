package dev.archetypes.example.spring.web;

import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.product.SerialNumber;
import java.time.Instant;
import java.util.List;

/**
 * What became of one stock-tracked product on a sales order (Phase 16): {@code RESERVED} with its serial numbers,
 * {@code WAITING} at a position on the waiting list, {@code FULFILLED} or {@code CANCELLED}; a reserved service also
 * lists its booked slots (Phase 16b).
 */
public record OrderStockView(String product, String state, List<String> serials, Integer waitingPosition,
        List<Slot> slots) {

    /** A booked slot of a service (Phase 16b): when it is scheduled and where its delivery has got to. */
    public record Slot(String serial, Instant scheduledStart, Instant scheduledEnd, String status) {}

    static OrderStockView of(OrderStock.ProductStock stock) {
        return new OrderStockView(stock.product().identifier(), stock.state().name(),
                stock.serials().stream().map(SerialNumber::identifier).toList(), stock.waitingPosition(),
                stock.slots().stream().map(slot -> new Slot(slot.serial().identifier(), slot.scheduledStart(),
                        slot.scheduledEnd(), slot.status().name())).toList());
    }
}
