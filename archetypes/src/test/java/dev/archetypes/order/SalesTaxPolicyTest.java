package dev.archetypes.order;

import static dev.archetypes.order.Fixtures.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SalesTaxPolicyTest {

    /** Table 9.8: UK VAT in October 2003. */
    static SalesTaxPolicies vat() {
        SalesTaxPolicies policies = new SalesTaxPolicies();
        policies.addSalesTaxPolicy(new SalesTaxPolicy("standardRate", new BigDecimal("17.5")));
        policies.addSalesTaxPolicy(new SalesTaxPolicy("reducedRate", new BigDecimal("5")));
        policies.addSalesTaxPolicy(new SalesTaxPolicy("zeroRate", BigDecimal.ZERO));
        policies.addSalesTaxPolicy(new SalesTaxPolicy("exempt", BigDecimal.ZERO));
        return policies;
    }

    @Test
    @DisplayName("§9.9 a sales tax policy records the prevailing rate for a category of tax")
    void tableNinePointEight() {
        SalesTaxPolicies policies = vat();

        assertThat(policies.salesTaxPolicies()).extracting(SalesTaxPolicy::taxationType)
                .containsExactly("standardRate", "reducedRate", "zeroRate", "exempt");
        assertThat(policies.findSalesTaxPolicy("reducedRate"))
                .contains(new SalesTaxPolicy("reducedRate", new BigDecimal("5")));
        assertThat(policies.taxOnLine("standardRate", null).calculateTax(gbp("40"))).isEqualTo(gbp("7"));
    }

    @Test
    @DisplayName("§9.9 zero-rated and exempt both charge nothing but stay separate categories")
    void zeroRatedAndExempt() {
        SalesTaxPolicies policies = vat();

        assertThat(policies.taxOnLine("zeroRate", "children's clothing"))
                .isEqualTo(new TaxOnLine("zeroRate", BigDecimal.ZERO, "children's clothing"));
        assertThat(policies.taxOnLine("exempt", null).calculateTax(gbp("40"))).isEqualTo(gbp("0"));
        assertThat(policies.taxOnLine("exempt", null)).isNotEqualTo(policies.taxOnLine("zeroRate", null));
    }

    @Test
    @DisplayName("§9.9 a tax on a line is a snapshot: a later change of rate leaves it alone")
    void snapshot() {
        SalesTaxPolicies policies = vat();
        TaxOnLine before = policies.taxOnLine("standardRate", null);

        policies.removeSalesTaxPolicy("standardRate");
        policies.addSalesTaxPolicy(new SalesTaxPolicy("standardRate", new BigDecimal("20")));

        assertThat(before.taxationRate()).isEqualByComparingTo("17.5");
        assertThat(policies.taxOnLine("standardRate", null).taxationRate()).isEqualByComparingTo("20");
    }

    @Test
    @DisplayName("§9.9 each category has one prevailing rate")
    void uniqueTypes() {
        SalesTaxPolicies policies = vat();
        assertThatThrownBy(() -> policies.addSalesTaxPolicy(new SalesTaxPolicy("standardRate", BigDecimal.TEN)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§9.9")
                .hasMessageContaining("standardRate");
        assertThatThrownBy(() -> policies.addSalesTaxPolicy(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("§9.9 taxing at a category with no policy is an error")
    void unknownType() {
        SalesTaxPolicies policies = vat();
        assertThat(policies.removeSalesTaxPolicy("exempt")).isTrue();
        assertThat(policies.removeSalesTaxPolicy("exempt")).isFalse();
        assertThat(policies.findSalesTaxPolicy("exempt")).isEmpty();
        assertThatThrownBy(() -> policies.taxOnLine("exempt", null))
                .isInstanceOf(NoSuchElementException.class).hasMessageContaining("exempt");
    }

    @Test
    @DisplayName("§9.9 a policy has a category and a rate that isn't negative")
    void policyRules() {
        assertThatThrownBy(() -> new SalesTaxPolicy("standardRate", new BigDecimal("-1")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("§9.9");
        assertThatThrownBy(() -> new SalesTaxPolicy(" ", BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SalesTaxPolicy("x", null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("taxationRate");
    }
}
