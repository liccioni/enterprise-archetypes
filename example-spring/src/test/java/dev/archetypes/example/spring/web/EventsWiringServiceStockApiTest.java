package dev.archetypes.example.spring.web;

import org.springframework.boot.test.context.SpringBootTest;

/** Service inventory with order events applied to stock from an application event. */
@SpringBootTest(properties = "archetypes.inventory.wiring=events")
class EventsWiringServiceStockApiTest extends ServiceStockApiTest {}
