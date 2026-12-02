package dev.archetypes.rule;

import java.util.List;
import java.util.Objects;

/** List copying shared by the rule records. */
final class Lists {

    private Lists() {}

    /** An unmodifiable copy, empty for null; a null element is an NPE naming {@code field}. */
    static <T> List<T> copy(List<T> list, String field) {
        if (list == null) {
            return List.of();
        }
        list.forEach(element -> Objects.requireNonNull(element, field));
        return List.copyOf(list);
    }
}
