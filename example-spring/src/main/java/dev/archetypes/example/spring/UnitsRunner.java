package dev.archetypes.example.spring;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.spring.product.ProductMeasures;
import dev.archetypes.example.spring.quantity.JpaUnitConverter;
import dev.archetypes.example.spring.quantity.UnitRegistry;
import dev.archetypes.money.Money;
import dev.archetypes.product.Price;
import dev.archetypes.product.ProductCatalog;
import dev.archetypes.product.ProductIdentifier;
import dev.archetypes.product.ProductType;
import dev.archetypes.quantity.BaseUnit;
import dev.archetypes.quantity.Units;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds units for the demo (Phase 18b, ch 10 and §7.24): centimetre and foot, conversions centimetre↔metre and
 * foot→metre (one way, to show the library doesn't invert a conversion by itself), and speaker cable sold by the metre,
 * also in centimetres and feet, at £3.00 a metre.
 *
 * <p>Runs after {@link ExchangeRatesRunner}, under {@link WidgetSaleRunner}'s property, in one transaction.
 */
@Component
@org.springframework.core.annotation.Order(8)
@ConditionalOnProperty(name = WidgetSaleRunner.ENABLED, havingValue = "true")
public class UnitsRunner implements CommandLineRunner {

    static final String CABLE = "CABLE-1";

    private final UnitRegistry units;
    private final JpaUnitConverter conversions;
    private final ProductCatalog catalog;
    private final ProductMeasures measures;
    private final CurrencyRegistry currencies;

    UnitsRunner(UnitRegistry units, JpaUnitConverter conversions, ProductCatalog catalog, ProductMeasures measures,
            CurrencyRegistry currencies) {
        this.units = units;
        this.conversions = conversions;
        this.catalog = catalog;
        this.measures = measures;
        this.currencies = currencies;
    }

    @Override
    @Transactional
    public void run(String... args) {
        BaseUnit cm = units.add("centimetre", "cm", "a hundredth of a metre");
        BaseUnit ft = units.add("foot", "ft", "0.3048 metre, by international agreement");
        conversions.add(cm, Units.METER, new BigDecimal("0.01"));
        conversions.add(Units.METER, cm, new BigDecimal("100"));
        conversions.add(ft, Units.METER, new BigDecimal("0.3048"));
        Money perMetre = new Money(new BigDecimal("3.00"), currencies.currency("GBP"));
        ProductType cable = new ProductType(new ProductIdentifier(CABLE), "Speaker cable",
                "Two-core speaker cable, cut to length", List.of(), List.of(),
                List.of(new Price(perMetre, ValidityPeriod.ALWAYS, null)));
        catalog.addProductType(cable);
        measures.save(cable, Units.METER, List.of(cm, ft));
    }
}
