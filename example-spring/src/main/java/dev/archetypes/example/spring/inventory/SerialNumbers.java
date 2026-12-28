package dev.archetypes.example.spring.inventory;

import dev.archetypes.product.SerialNumber;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The serial numbers the app gives new stock: {@code <product>-<4-digit sequence>}, continuing after the product's
 * highest number so new stock never collides with what is already there (Phase 16).
 */
public final class SerialNumbers {

    private SerialNumbers() {}

    /**
     * The next {@code count} serial numbers for {@code productId}; serials of other products, or not in the pattern,
     * are ignored.
     *
     * @throws IllegalArgumentException if {@code count} is below 1
     */
    public static List<SerialNumber> next(String productId, Collection<SerialNumber> existing, int count) {
        return next(productId, existing, 0, count);
    }

    /**
     * The same, numbered after {@code highestGiven} too: the highest number ever given, which delivered stock no
     * longer shows.
     */
    public static List<SerialNumber> next(String productId, Collection<SerialNumber> existing, int highestGiven,
            int count) {
        if (count < 1) {
            throw new IllegalArgumentException("count must be at least 1: " + count);
        }
        Pattern ours = Pattern.compile(Pattern.quote(productId) + "-(\\d+)");
        int highest = existing.stream()
                .map(serial -> ours.matcher(serial.identifier()))
                .filter(java.util.regex.Matcher::matches)
                .mapToInt(match -> Integer.parseInt(match.group(1)))
                .max()
                .orElse(0);
        highest = Math.max(highest, highestGiven);
        return IntStream.rangeClosed(highest + 1, highest + count)
                .mapToObj(n -> new SerialNumber("%s-%04d".formatted(productId, n)))
                .toList();
    }

    /** The sequence number of a serial this class gave {@code productId}, e.g. 21 for {@code W-1-0021}. */
    static int numberOf(String productId, SerialNumber serial) {
        return Integer.parseInt(serial.identifier().substring(productId.length() + 1));
    }
}
