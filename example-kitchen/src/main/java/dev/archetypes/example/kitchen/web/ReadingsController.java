package dev.archetypes.example.kitchen.web;

import dev.archetypes.example.kitchen.Overview;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** One reading at a site over time, oldest first, for the site page's chart: the last 30 days unless dates are given. */
@RestController
class ReadingsController {

    private final Overview overview;

    ReadingsController(Overview overview) {
        this.overview = overview;
    }

    @GetMapping("/api/kitchen/readings")
    List<ReadingPoint> readings(@RequestParam String site, @RequestParam String variable,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
        return overview.readings(site, variable, from, to);
    }
}
