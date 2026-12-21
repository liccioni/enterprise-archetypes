package dev.archetypes.quantity;

import static dev.archetypes.quantity.Units.CANDELA;
import static dev.archetypes.quantity.Units.KILOGRAM;
import static dev.archetypes.quantity.Units.MAN_HOUR;
import static dev.archetypes.quantity.Units.METER;
import static dev.archetypes.quantity.Units.ONE;
import static dev.archetypes.quantity.Units.SECOND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UnitTest {

    @Test
    @DisplayName("§10.7 SI has seven base units in the SI system")
    void sevenSiBaseUnits() {
        List<BaseUnit> si = List.of(METER, KILOGRAM, SECOND, Units.AMPERE, Units.KELVIN, Units.MOLE, CANDELA);
        assertThat(si).extracting(BaseUnit::symbol).containsExactly("m", "kg", "s", "A", "K", "mol", "cd");
        assertThat(si).extracting(BaseUnit::name)
                .containsExactly("meter", "kilogram", "second", "ampere", "kelvin", "mole", "candela");
        assertThat(si).allSatisfy(unit -> {
            assertThat(unit.systemOfUnits()).isEqualTo(SystemOfUnits.SI);
            assertThat(unit.definition()).isNotBlank();
        });
        assertThat(SystemOfUnits.SI).isEqualTo(new SystemOfUnits("SI", "BIPM"));
    }

    @Test
    @DisplayName("§10.9 a man-hour has no symbol and no system of units")
    void manHour() {
        assertThat(MAN_HOUR.name()).isEqualTo("man-hour");
        assertThat(MAN_HOUR.symbol()).isNull();
        assertThat(MAN_HOUR.systemOfUnits()).isNull();
    }

    @Test
    @DisplayName("§10.8 a derived unit is a product of units raised to powers")
    void derivedUnit() {
        Unit speed = METER.per(SECOND);
        assertThat(speed).isInstanceOf(DerivedUnit.class);
        assertThat(speed.terms()).containsExactly(new DerivedUnitTerm(METER, 1), new DerivedUnitTerm(SECOND, -1));
        assertThat(speed.symbol()).isEqualTo("m·s^-1");
        assertThat(speed.name()).isEqualTo("meter·second^-1");
        assertThat(speed.systemOfUnits()).isEqualTo(SystemOfUnits.SI);
        assertThat(speed.definition()).isNull();
        assertThat(KILOGRAM.times(METER).per(SECOND).per(SECOND).symbol()).isEqualTo("kg·m·s^-2");
    }

    @Test
    @DisplayName("§10.8 Table 10.4: area, volume and wave number")
    void table10_4() {
        assertThat(METER.times(METER).symbol()).isEqualTo("m^2");
        assertThat(METER.times(METER).times(METER).symbol()).isEqualTo("m^3");
        assertThat(ONE.per(METER).symbol()).isEqualTo("m^-1");
    }

    @Test
    @DisplayName("§10.8 derived units are kept in one canonical form")
    void canonicalForm() {
        assertThat(METER.times(SECOND).per(SECOND)).isEqualTo(METER);
        assertThat(METER.per(METER)).isEqualTo(ONE);
        assertThat(METER.per(SECOND))
                .isEqualTo(DerivedUnit.of(List.of(new DerivedUnitTerm(SECOND, -1), new DerivedUnitTerm(METER, 1))));
        assertThat(METER.times(ONE)).isEqualTo(METER);
        assertThat(DerivedUnit.of(List.of(new DerivedUnitTerm(METER, 2))))
                .isEqualTo(new DerivedUnit(List.of(new DerivedUnitTerm(METER, 2))));
        assertThat(DerivedUnit.of(List.of(new DerivedUnitTerm(ONE, 3), new DerivedUnitTerm(METER, 1))))
                .isEqualTo(METER);
    }

    @Test
    @DisplayName("§10.8 a unit mixing systems belongs to none")
    void mixedSystems() {
        Unit perHour = KILOGRAM.per(MAN_HOUR);
        assertThat(perHour.systemOfUnits()).isNull();
        assertThat(perHour.symbol()).isNull();
        assertThat(perHour.name()).isEqualTo("kilogram·man-hour^-1");
    }

    @Test
    void malformedUnitsAreRefused() {
        assertThatThrownBy(() -> new DerivedUnitTerm(METER, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DerivedUnitTerm(null, 1))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("unit");
        assertThatThrownBy(() -> new DerivedUnit(List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DerivedUnit(List.of(new DerivedUnitTerm(METER, 1))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DerivedUnit(List.of(new DerivedUnitTerm(METER, 1), new DerivedUnitTerm(METER, 1))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DerivedUnit(List.of(new DerivedUnitTerm(ONE, 2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BaseUnit(" ", "x", null, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BaseUnit("inch", " ", null, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("§10.8 multiplying commutes even for different units that share a name")
    void sameNamedUnitsCommute() {
        BaseUnit shortTon = new BaseUnit("ton", "tn", "2000 pounds", null);
        BaseUnit metricTon = new BaseUnit("ton", "t", "1000 kilograms", null);
        assertThat(shortTon.times(metricTon)).isEqualTo(metricTon.times(shortTon));
        assertThat(new Quantity(java.math.BigDecimal.ONE, shortTon.times(metricTon))
                        .add(new Quantity(java.math.BigDecimal.ONE, metricTon.times(shortTon))).amount())
                .isEqualByComparingTo("2");
    }

    @Test
    @DisplayName("§10.8 terms order the same way when units differ only in their system of units")
    void sameNamedUnitsInDifferentSystems() {
        BaseUnit imperialGallon = new BaseUnit("gallon", "gal", null, new SystemOfUnits("Imperial", "UK"));
        BaseUnit usGallon = new BaseUnit("gallon", "gal", null, new SystemOfUnits("US customary", "NIST"));
        BaseUnit plainGallon = new BaseUnit("gallon", "gal", null, null);

        assertThat(imperialGallon.times(usGallon)).isEqualTo(usGallon.times(imperialGallon));
        assertThat(new DerivedUnit(List.of(new DerivedUnitTerm(usGallon, 1), new DerivedUnitTerm(plainGallon, 1),
                new DerivedUnitTerm(imperialGallon, 1))).terms())
                .extracting(DerivedUnitTerm::unit).containsExactly(plainGallon, imperialGallon, usGallon);
    }
}
