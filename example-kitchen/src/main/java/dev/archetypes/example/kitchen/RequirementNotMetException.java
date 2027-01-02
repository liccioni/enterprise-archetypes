package dev.archetypes.example.kitchen;

import tools.jackson.databind.node.ObjectNode;

/**
 * A party doesn't meet a responsibility's requirements, by the library's assessment of their capabilities: a 400
 * that carries the explanation, as the JSON {@code RuleEvaluation} writes (or {@code missing} and {@code message}
 * when a capability the rule needs was never recorded).
 */
public class RequirementNotMetException extends IllegalArgumentException {

    private final transient ObjectNode explanation;

    public RequirementNotMetException(String message, ObjectNode explanation) {
        super(message);
        this.explanation = explanation;
    }

    public ObjectNode explanation() {
        return explanation;
    }
}
