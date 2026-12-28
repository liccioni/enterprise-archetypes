package dev.archetypes.example.spring.inventory;

import java.time.Instant;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serves the waiting list every minute (bug #95), so slots a capacity manager releases as time passes reach the orders
 * waiting for them without anyone adding stock.
 */
@Component
public class WaitingListServer {

    private final OrderStock orderStock;

    WaitingListServer(OrderStock orderStock) {
        this.orderStock = orderStock;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    @Transactional
    public void serve() {
        orderStock.serveWaitingList(Instant.now());
    }
}
