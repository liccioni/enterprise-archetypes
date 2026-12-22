package dev.archetypes.product;

import static dev.archetypes.product.PriceTest.gbp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.common.ValidityPeriod;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ServiceTypeTest {

    static final ProductType HAIRCUT_PRODUCT = new ProductType(new ProductIdentifier("HAIRCUT"), "Haircut",
            "cut and style", List.of(), List.of(), List.of(new Price(gbp("20"))));
    static final Instant OPENS = Instant.parse("2027-01-01T00:00:00Z");
    static final Instant CLOSES = Instant.parse("2028-01-01T00:00:00Z");
    static final ServiceType HAIRCUT = new ServiceType(HAIRCUT_PRODUCT, ValidityPeriod.between(OPENS, CLOSES));

    @Test
    @DisplayName("§7.26 a service type is a product type with a period of operation")
    void wrapsProductType() {
        assertThat(HAIRCUT.type()).isEqualTo(HAIRCUT_PRODUCT);
        assertThat(HAIRCUT.id()).isEqualTo(new ProductIdentifier("HAIRCUT"));
        assertThat(HAIRCUT.periodOfOperation()).isEqualTo(ValidityPeriod.between(OPENS, CLOSES));
    }

    @Test
    @DisplayName("§7.26 the period of operation is optional and then always")
    void periodOptional() {
        ServiceType always = new ServiceType(HAIRCUT_PRODUCT, null);
        assertThat(always.periodOfOperation()).isEqualTo(ValidityPeriod.ALWAYS);
        assertThat(new ServiceType(HAIRCUT_PRODUCT).periodOfOperation()).isEqualTo(ValidityPeriod.ALWAYS);
        assertThat(always.isAvailableAt(Instant.parse("1999-01-01T00:00:00Z"))).isTrue();
    }

    @Test
    @DisplayName("§7.26 a service type is available only over its period of operation")
    void availability() {
        assertThat(HAIRCUT.isAvailableAt(OPENS)).isTrue();
        assertThat(HAIRCUT.isAvailableAt(OPENS.minusSeconds(1))).isFalse();
        assertThat(HAIRCUT.isAvailableAt(CLOSES)).isFalse();
    }

    @Test
    @DisplayName("§7.26 a service type needs a product type")
    void requiresType() {
        assertThatThrownBy(() -> new ServiceType(null, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("type");
    }

    @Test
    @DisplayName("§7.26 service types with the same product identifier are equal whatever their period")
    void equalityByIdentifier() {
        ServiceType reopened = new ServiceType(HAIRCUT_PRODUCT, ValidityPeriod.from(CLOSES));
        assertThat(reopened).isEqualTo(HAIRCUT).hasSameHashCodeAs(HAIRCUT);
        ProductType shave = new ProductType(new ProductIdentifier("SHAVE"), "Shave", null, List.of(), List.of(),
                List.of(new Price(gbp("10"))));
        assertThat(new ServiceType(shave)).isNotEqualTo(HAIRCUT);
        assertThat(HAIRCUT).isNotEqualTo(HAIRCUT_PRODUCT);
    }

    @Test
    @DisplayName("§7.26 delivery ends in COMPLETED or CANCELLED")
    void finalStatuses() {
        assertThat(ServiceDeliveryStatus.values()).containsExactly(ServiceDeliveryStatus.SCHEDULED,
                ServiceDeliveryStatus.EXECUTING, ServiceDeliveryStatus.CANCELLED, ServiceDeliveryStatus.COMPLETED);
        assertThat(ServiceDeliveryStatus.SCHEDULED.isFinal()).isFalse();
        assertThat(ServiceDeliveryStatus.EXECUTING.isFinal()).isFalse();
        assertThat(ServiceDeliveryStatus.CANCELLED.isFinal()).isTrue();
        assertThat(ServiceDeliveryStatus.COMPLETED.isFinal()).isTrue();
    }
}
