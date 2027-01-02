package dev.archetypes.example.persistence.rule;

/** Thrown when a rule set would be saved under a name another saved rule set already has. */
public class RuleSetNameTakenException extends RuntimeException {

    RuleSetNameTakenException(String name) {
        super("a rule set named " + name + " is already saved");
    }
}
