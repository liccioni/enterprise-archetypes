package dev.archetypes.example.spring;

import dev.archetypes.example.persistence.migration.ModuleMigrations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The shop's own migrations, in their own history, run after the shared ones (parties, roles, rule sets). */
@Configuration
public class ShopPersistence {

    @Bean
    ModuleMigrations shopMigrations() {
        return new ModuleMigrations("shop", "classpath:db/shop", "shop_schema_history", 100);
    }
}
