package dev.archetypes.example.terminal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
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
                        line -> assertThat(line).isEqualTo("10. Case \"Widgets arrived damaged\" closed"));
    }
}
