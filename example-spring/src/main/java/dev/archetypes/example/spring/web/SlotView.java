package dev.archetypes.example.spring.web;

import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.product.ServiceInstance;
import java.time.Instant;

/**
 * One slot of a service as the API shows it (Phase 16b): when it is scheduled, where its delivery has got to, which
 * order booked it, if any, and whether the capacity manager has it on sale now.
 */
record SlotView(
        String serial,
        Instant scheduledStart,
        Instant scheduledEnd,
        String status,
        Instant start,
        Instant end,
        Booking booking,
        boolean onSale) {

    record Booking(String reservationId, String orderId) {}

    static SlotView of(ServiceInstance slot, OrderStock.Booking booking, boolean onSale) {
        return new SlotView(slot.serialNumber().identifier(), slot.scheduledStart(), slot.scheduledEnd(),
                slot.status().name(), slot.start(), slot.end(), booking == null ? null
                        : new Booking(booking.reservation().identifier(), booking.order().identifier()),
                onSale);
    }
}
