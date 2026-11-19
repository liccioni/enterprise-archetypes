package dev.archetypes.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RuleViolationExceptionTest {

    @Test
    void messageStartsWithTheSection() {
        RuleViolationException e = new RuleViolationException("§5.7", "an organization can't be an Employee");
        assertThat(e.section()).isEqualTo("§5.7");
        assertThat(e.getMessage()).isEqualTo("§5.7 an organization can't be an Employee");
    }
}
