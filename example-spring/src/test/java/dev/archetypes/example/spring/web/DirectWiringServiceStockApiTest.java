package dev.archetypes.example.spring.web;

import org.springframework.boot.test.context.SpringBootTest;

/** Service inventory with the controller calling the stock directly (the default wiring). */
@SpringBootTest
class DirectWiringServiceStockApiTest extends ServiceStockApiTest {}
