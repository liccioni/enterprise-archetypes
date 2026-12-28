package dev.archetypes.example.spring.inventory;

import dev.archetypes.order.Order;
import dev.archetypes.order.OrderEvent;
import java.time.Instant;

/**
 * Published, with the events wiring, after the order manager processes {@code event}, which turned {@code before}
 * into {@code after} (Phase 16). Listeners run in the publisher's transaction, so a refusal rolls the event back.
 */
public record OrderEventProcessed(Order before, Order after, OrderEvent event, Instant at) {}
