package dev.archetypes.example.persistence.money;

import static dev.archetypes.example.persistence.testing.FieldByField.assertSameFields;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.IsoCountryCode;
import dev.archetypes.money.Currency;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class CurrencyRegistryTest {

    private final CurrencyRegistry registry = new CurrencyRegistry();

    @Test
    void gbpIsTheCurrencyTheStoryBuilds() {
        Currency story = Currency.iso("GBP", "£", "p", List.of(IsoCountryCode.of("GB")));

        Currency gbp = registry.currency("GBP");

        assertThat(gbp).isEqualTo(story);
        assertSameFields(gbp, story);
    }

    @Test
    void knowsPoundsEurosAndDollars() {
        assertThat(registry.currency("EUR").majorUnitSymbol()).isEqualTo("€");
        assertThat(registry.currency("USD").majorUnitSymbol()).isEqualTo("$");
    }

    @Test
    void anUnknownCodeIsAnErrorNotAGuess() {
        assertThatThrownBy(() -> registry.currency("XYZ"))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("XYZ");
    }

    @Test
    void refusesToStoreACurrencyItCouldNotReadBack() {
        Currency yen = Currency.iso("JPY", "¥", null, List.of(IsoCountryCode.of("JP")));

        assertThat(registry.codeOf(registry.currency("GBP"))).isEqualTo("GBP");
        assertThatThrownBy(() -> registry.codeOf(yen))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessageContaining("JPY");
    }

    @Test
    void listsEveryCurrencyInTheOrderRegistered() {
        assertThat(registry.all()).extracting(Currency::alphabeticCode).containsExactly("GBP", "EUR", "USD");
    }
}
