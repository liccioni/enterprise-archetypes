package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The kitchen's role and relationship types are seeded by its migrations: no main source defines or builds one. */
class NoTypeDefinitionsInCodeTest {

    private static final List<String> FORBIDDEN = List.of(
            "defineRoleType(", "defineRelationshipType(", "new PartyRoleType(", "new PartyRelationshipType(");

    @Test
    void noMainSourceDefinesARoleOrRelationshipType() throws IOException {
        Path main = Path.of("src/main/java");
        assertThat(main).isDirectory();

        List<String> offenders;
        try (Stream<Path> sources = Files.walk(main)) {
            offenders = sources.filter(path -> path.toString().endsWith(".java"))
                    .filter(NoTypeDefinitionsInCodeTest::definesAType)
                    .map(Path::toString)
                    .sorted()
                    .toList();
        }
        assertThat(offenders).as("main sources that define a type").isEmpty();
    }

    private static boolean definesAType(Path source) {
        try {
            String text = Files.readString(source);
            return FORBIDDEN.stream().anyMatch(text::contains);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
