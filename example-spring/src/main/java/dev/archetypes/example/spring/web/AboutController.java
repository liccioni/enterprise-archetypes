package dev.archetypes.example.spring.web;

import dev.archetypes.example.spring.inventory.OrderStockTrigger;
import java.time.Instant;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * What is running, so a deploy can be checked from the page: the build's version and commit, when it started, and
 * how orders reach the stock ({@code direct} or {@code events}, Phase 16).
 */
@RestController
class AboutController {

    record About(String version, String commit, Instant startedAt, String inventoryWiring) {}

    private final About about;

    AboutController(BuildProperties build, ApplicationContext context, OrderStockTrigger stock) {
        this.about = new About(build.getVersion(), build.get("commit"),
                Instant.ofEpochMilli(context.getStartupDate()), stock.wiring().label());
    }

    @GetMapping("/api/about")
    About about() {
        return about;
    }
}
