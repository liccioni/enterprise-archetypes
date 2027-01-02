package dev.archetypes.example.spring.quantity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.quantity.BaseUnit;
import dev.archetypes.quantity.DerivedUnit;
import dev.archetypes.quantity.DerivedUnitTerm;
import dev.archetypes.quantity.Unit;
import dev.archetypes.quantity.Units;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Unit references (Phase 18b, ch 10): the library's built-in units and the app's added ones by symbol, and derived
 * units written as terms, as the API and the page take them.
 */
@SpringBootTest
class UnitRegistryTest {

    @Autowired
    UnitRegistry units;

    private static String unique() {
        return "u" + UUID.randomUUID().toString().substring(0, 6);
    }

    @Test
    void listsTheBuiltInsFirst() {
        assertThat(units.all()).startsWith(Units.METER, Units.KILOGRAM, Units.SECOND, Units.AMPERE, Units.KELVIN,
                Units.MOLE, Units.CANDELA, Units.MAN_HOUR, Units.ONE);
    }

    @Test
    void resolvesSymbolsManHourAndOne() {
        assertThat(units.unit("kg")).isEqualTo(Units.KILOGRAM);
        assertThat(units.unit(" m ")).isEqualTo(Units.METER);
        assertThat(units.unit("man-hour")).isEqualTo(Units.MAN_HOUR);
        assertThat(units.unit("1")).isEqualTo(Units.ONE);
    }

    @Test
    void parsesDerivedUnits() {
        Unit area = units.unit("m^2");
        assertThat(area).isInstanceOf(DerivedUnit.class);
        assertThat(area.name()).isEqualTo("meter^2");
        assertThat(units.unit("kg*m/s^2").symbol()).isEqualTo("kg·m·s^-2");
        assertThat(units.unit("kg m / s^2")).isEqualTo(units.unit("kg*m/s^2"));
        assertThat(units.unit("m/s")).isEqualTo(Units.METER.per(Units.SECOND));
        assertThat(units.unit("m^1")).isEqualTo(Units.METER);
    }

    @Test
    void refusesMalformedReferences() {
        assertThatThrownBy(() -> units.unit("m^0")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("m^0");
        assertThatThrownBy(() -> units.unit("m m")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("m appears twice");
        assertThatThrownBy(() -> units.unit("m/")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("after /");
        assertThatThrownBy(() -> units.unit("m/s/s")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("one /");
        assertThatThrownBy(() -> units.unit("xyz")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no unit xyz");
        assertThatThrownBy(() -> units.unit("m^x")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("m^x");
        assertThatThrownBy(() -> units.unit("1*m")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("1");
        assertThatThrownBy(() -> units.unit(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> units.unit("/s")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("a unit is required");
        assertThatThrownBy(() -> units.unit(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void boundsPowersAndNamesTheToken() {
        assertThat(units.unit("m^99").terms().getFirst().power()).isEqualTo(99);
        assertThat(units.unit("m/s^99").terms().getLast().power()).isEqualTo(-99);
        assertThat(units.unit("m^-99").terms().getFirst().power()).isEqualTo(-99);
        assertThatThrownBy(() -> units.unit("m^100")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("m^100").hasMessageContaining("power");
        assertThatThrownBy(() -> units.unit("m^99999999999")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("m^99999999999").hasMessageContaining("power");
        assertThatThrownBy(() -> units.unit("m/s^-2147483648")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("s^-2147483648").hasMessageContaining("power");
    }

    @Test
    void refusesASeparatorWithNothingOnOneSide() {
        for (String reference : new String[] {"m*", "*m", "m*/s", "m/s*", "m/*s", "m * "}) {
            assertThatThrownBy(() -> units.unit(reference)).as(reference).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("both sides");
        }
    }

    @Test
    void takesOneAsANumerator() {
        assertThat(units.unit("1/s")).isEqualTo(new DerivedUnit(List.of(
                new DerivedUnitTerm(Units.SECOND, -1))));
        assertThat(units.unit(" 1 / s^2 ").symbol()).isEqualTo("s^-2");
        assertThat(units.unit(units.referenceOf(units.unit("1/s")))).isEqualTo(units.unit("1/s"));
        assertThatThrownBy(() -> units.unit("1/1")).hasMessageContaining("1 can't be a term");
        assertThatThrownBy(() -> units.unit("1*m/s")).hasMessageContaining("1 can't be a term");
    }

    @Test
    void refusesSymbolsAndNamesThatCopyAnotherUnit() {
        assertThatThrownBy(() -> units.add("thing " + unique(), "meter", null)).hasMessageContaining("already");
        assertThatThrownBy(() -> units.add("thing " + unique(), "man-hour", null)).hasMessageContaining("already");
        String symbol = unique();
        units.add("name " + symbol, symbol, null);
        assertThatThrownBy(() -> units.add(symbol, unique(), null)).hasMessageContaining("already");
        String named = unique();
        units.add(named + "name", named, null);
        assertThatThrownBy(() -> units.add("other " + unique(), named + "name", null))
                .hasMessageContaining("already");
    }

    @Test
    void addsAUnitAndRefusesClashes() {
        String symbol = unique();
        BaseUnit added = units.add("name " + symbol, symbol, "a test unit");
        assertThat(added.systemOfUnits()).isNull();
        assertThat(units.unit(symbol)).isEqualTo(added);
        assertThat(units.unit(symbol + "^2").name()).isEqualTo("name " + symbol + "^2");
        assertThat(units.all()).contains(added);
        assertThatThrownBy(() -> units.add("other", symbol, null)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already");
        assertThatThrownBy(() -> units.add("name " + symbol, unique(), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("already");
        assertThatThrownBy(() -> units.add("metre", "m", null)).hasMessageContaining("already");
        assertThatThrownBy(() -> units.add("meter", unique(), null)).hasMessageContaining("already");
        assertThatThrownBy(() -> units.add("man-hour", unique(), null)).hasMessageContaining("already");
        assertThatThrownBy(() -> units.add("thing", "a/b", null)).hasMessageContaining("symbol");
        assertThatThrownBy(() -> units.add("thing", "12", null)).hasMessageContaining("symbol");
        assertThatThrownBy(() -> units.add(" ", unique(), null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> units.add(null, unique(), null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> units.add("thing", null, null)).hasMessageContaining("symbol");
        String plain = unique();
        assertThat(units.add("plain " + plain, plain, "  ").definition()).isNull();
        assertThatThrownBy(() -> units.add("one", unique(), null)).hasMessageContaining("already");
        assertThatThrownBy(() -> units.add("1", unique(), null)).hasMessageContaining("already");
    }

    @Test
    void referenceOfRoundTrips() {
        for (String reference : new String[] {"m", "man-hour", "1", "m^2", "kg*m*s^-2"}) {
            Unit unit = units.unit(reference);
            assertThat(units.unit(units.referenceOf(unit))).isEqualTo(unit);
        }
        assertThat(units.referenceOf(units.unit("kg m/s^2"))).isEqualTo("kg*m*s^-2");
        assertThat(units.referenceOf(Units.MAN_HOUR)).isEqualTo("man-hour");
    }
}
