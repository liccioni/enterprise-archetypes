package dev.archetypes.example.terminal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class StoryTest {

    @Test
    void tellsTheStoryInOrder() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        Story.run(new PrintStream(bytes, true, StandardCharsets.UTF_8));

        assertThat(bytes.toString(StandardCharsets.UTF_8).lines().toList())
                .satisfiesExactly(
                        line -> assertThat(line).startsWith("1. Registered organization Acme Ltd"),
                        line -> assertThat(line).startsWith("2. Registered person Alice Smith"),
                        line -> assertThat(line).startsWith("3. Acme Ltd plays Employer"),
                        line -> assertThat(line).startsWith("4. Alice Smith plays Employee"),
                        line -> assertThat(line).startsWith(
                                "5. Employment formed: Acme Ltd (Employer) -> Alice Smith (Employee)"),
                        line -> assertThat(line).startsWith("6. Refused: §5.7"),
                        line -> assertThat(line).isEqualTo(
                                "7. Alice Smith logs 7.5 man-hours at £18.37 an hour: £137.78 (137.775 before rounding)"),
                        line -> assertThat(line).isEqualTo("8. Bob Jones (Customer) phones Alice Smith (Customer"
                                + " service representative): case \"Widgets arrived damaged\" opened"),
                        line -> assertThat(line).isEqualTo(
                                "9. Action \"Send replacement widgets\": Pending -> Replacement sent"),
                        line -> assertThat(line).isEqualTo("10. Case \"Widgets arrived damaged\" closed"),
                        line -> assertThat(line).isEqualTo(
                                "11. Acme Ltd lists Widget (WIDGET-1): £2.50 each, or £2.25 each for 10 or more"),
                        line -> assertThat(line).isEqualTo("12. Acme Ltd stocks 20 widgets and reserves 12 for Bob Jones"),
                        line -> assertThat(line).isEqualTo(
                                "13. Sales order for Bob Jones opened: 12 x Widget at £2.25 + VAT 17.5% = £31.73"),
                        line -> assertThat(line).isEqualTo(
                                "14. Despatched 12 widgets; Bob Jones paid £31.73 by card; balance £0.00"),
                        line -> assertThat(line).isEqualTo("15. Order closed"));
    }

    @Test
    void mainTellsTheStoryOnStandardOut() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream standardOut = System.out;
        System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
        try {
            Story.main(new String[0]);
        } finally {
            System.setOut(standardOut);
        }

        List<String> lines = bytes.toString(StandardCharsets.UTF_8).lines().toList();
        assertThat(lines).hasSize(15).endsWith("15. Order closed");
        assertThat(lines.getFirst()).startsWith("1. Registered organization Acme Ltd");
    }
}
