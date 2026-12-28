package dev.archetypes.example.spring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * A small Spring Boot app whose JPA entities map to and from the archetypes library's types at the edge, as a host
 * application's would. The library itself knows nothing of Spring or JPA.
 */
@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class ArchetypesApplication {

    public static void main(String[] args) {
        SpringApplication.run(ArchetypesApplication.class, args);
    }
}
