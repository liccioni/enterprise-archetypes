package dev.archetypes.example.spring.web;

import java.time.Instant;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** What is running, so a deploy can be checked from the page: the build's version and commit, and when it started. */
@RestController
class AboutController {

    record About(String version, String commit, Instant startedAt) {}

    private final About about;

    AboutController(BuildProperties build, ApplicationContext context) {
        this.about = new About(build.getVersion(), build.get("commit"),
                Instant.ofEpochMilli(context.getStartupDate()));
    }

    @GetMapping("/api/about")
    About about() {
        return about;
    }
}
