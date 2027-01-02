package dev.archetypes.example.persistence.rule;

import dev.archetypes.rule.RuleSet;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rule sets saved from the demo page's rule playground (ch 12), each under a unique name. Saving rule sets is the
 * app's concern, not the library's, so there is no library manager behind this.
 */
@Service
@Transactional
public class SavedRuleSets {

    /** A saved rule set: its identifier, its name (the rule set's), when it was last saved, and the set itself. */
    public record Saved(String id, String name, Instant savedAt, RuleSet ruleSet) {}

    private final SavedRuleSetRepository repository;

    SavedRuleSets(SavedRuleSetRepository repository) {
        this.repository = repository;
    }

    /** Every saved rule set, by name. */
    @Transactional(readOnly = true)
    public List<Saved> list() {
        return repository.findAllByOrderByNameAsc().stream().map(SavedRuleSets::saved).toList();
    }

    @Transactional(readOnly = true)
    public Optional<Saved> find(String id) {
        return repository.findById(id).map(SavedRuleSets::saved);
    }

    /**
     * Saves {@code ruleSet} under a new identifier.
     *
     * @throws RuleSetNameTakenException if a rule set with its name is already saved
     */
    public Saved save(RuleSet ruleSet) {
        Objects.requireNonNull(ruleSet, "ruleSet");
        requireNameFree(ruleSet.name(), null);
        return saved(repository.save(new SavedRuleSetEntity(UUID.randomUUID().toString(), ruleSet.name(),
                RuleSetJson.toJson(ruleSet), Instant.now())));
    }

    /**
     * Replaces the saved rule set {@code id} with {@code ruleSet}, which may rename it.
     *
     * @throws NoSuchElementException if nothing is saved under {@code id}
     * @throws RuleSetNameTakenException if another saved rule set has the new name
     */
    public Saved replace(String id, RuleSet ruleSet) {
        Objects.requireNonNull(ruleSet, "ruleSet");
        SavedRuleSetEntity entity = repository.findById(id).orElseThrow(() -> unknown(id));
        requireNameFree(ruleSet.name(), id);
        entity.name = ruleSet.name();
        entity.ruleSet = RuleSetJson.toJson(ruleSet);
        entity.savedAt = Instant.now();
        return saved(entity);
    }

    /**
     * Deletes the saved rule set {@code id}.
     *
     * @throws NoSuchElementException if nothing is saved under {@code id}
     */
    public void delete(String id) {
        repository.delete(repository.findById(id).orElseThrow(() -> unknown(id)));
    }

    private void requireNameFree(String name, String exceptId) {
        repository.findByName(name).filter(other -> !other.id.equals(exceptId)).ifPresent(other -> {
            throw new RuleSetNameTakenException(name);
        });
    }

    private static NoSuchElementException unknown(String id) {
        return new NoSuchElementException("no rule set " + id);
    }

    private static Saved saved(SavedRuleSetEntity entity) {
        return new Saved(entity.id, entity.name, entity.savedAt, RuleSetJson.fromJson(entity.ruleSet));
    }
}
