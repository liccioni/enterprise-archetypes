package dev.archetypes.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PartySummaryRoleInOrderTest {

    @Test
    @DisplayName("§9.6 Table 9.7 sorts the roles into buying and selling roles")
    void sides() {
        assertThat(Arrays.stream(PartySummaryRoleInOrder.values()).filter(r -> r.side() == OrderSide.BUYING))
                .containsExactly(PartySummaryRoleInOrder.ORDER_INITIATOR, PartySummaryRoleInOrder.PURCHASER,
                        PartySummaryRoleInOrder.ORDER_RECEIVER, PartySummaryRoleInOrder.ORDER_LINE_RECEIVER);
        assertThat(Arrays.stream(PartySummaryRoleInOrder.values()).filter(r -> r.side() == OrderSide.SELLING))
                .containsExactly(PartySummaryRoleInOrder.VENDOR, PartySummaryRoleInOrder.SALES_AGENT,
                        PartySummaryRoleInOrder.PAYMENT_RECEIVER);
    }
}
