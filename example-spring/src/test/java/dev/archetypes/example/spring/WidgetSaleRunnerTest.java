package dev.archetypes.example.spring;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@SpringBootTest(properties = WidgetSaleRunner.ENABLED + "=true")
@ExtendWith(OutputCaptureExtension.class)
class WidgetSaleRunnerTest {

    @Test
    void tellsTheWidgetSaleThroughTheDatabase(CapturedOutput output) {
        assertThat(output.getOut()).containsSubsequence(
                "1. Saved Acme Ltd and Bob Jones",
                "2. Catalog lists Widget (WIDGET-1): £2.50 each, or £2.25 each for 10 or more",
                "3. Sales order for Bob Jones opened: 12 x Widget at £2.25 + VAT 17.5% = £31.73",
                "4. Reloaded order: closed, 0 outstanding, balance £0.00");
    }
}
