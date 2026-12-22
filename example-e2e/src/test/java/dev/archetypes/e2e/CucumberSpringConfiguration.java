package dev.archetypes.e2e;

import dev.archetypes.example.spring.ArchetypesApplication;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.test.context.ActiveProfiles;

/**
 * The one Spring context every scenario shares: the whole app on a random port, under the e2e profile. Scenarios are
 * kept apart by {@link Hooks#emptySchema()}, not by fresh contexts.
 */
@CucumberContextConfiguration
@SpringBootTest(classes = {ArchetypesApplication.class, World.class}, webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("e2e")
class CucumberSpringConfiguration {}
