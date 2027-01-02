package dev.archetypes.example.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The module must never depend on the shop: no compiled class, main or test, may mention its packages. */
class NoShopDependencyTest {

    private static final String SHOP = "dev/archetypes/example/".concat("spring/");

    @Test
    void noClassMentionsTheShop() throws IOException {
        List<Path> roots = List.of(
                classesRoot(dev.archetypes.example.persistence.migration.ModuleMigrator.class),
                classesRoot(PersistenceTestApplication.class));
        assertThat(roots).hasSize(2).doesNotHaveDuplicates();

        List<String> offenders;
        try (Stream<Path> all = roots.stream().flatMap(NoShopDependencyTest::classFiles)) {
            offenders = all.filter(NoShopDependencyTest::mentionsShop).map(Path::toString).sorted().toList();
        }
        assertThat(offenders).as("classes that mention the shop").isEmpty();
    }

    private static Path classesRoot(Class<?> any) {
        try {
            return Path.of(any.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (java.net.URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Stream<Path> classFiles(Path root) {
        try {
            return Files.walk(root).filter(p -> p.toString().endsWith(".class"));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static boolean mentionsShop(Path classFile) {
        try {
            return new String(Files.readAllBytes(classFile), StandardCharsets.ISO_8859_1).contains(SHOP);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
