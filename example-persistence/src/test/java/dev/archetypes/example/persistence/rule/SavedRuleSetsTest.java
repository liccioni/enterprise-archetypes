package dev.archetypes.example.persistence.rule;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.archetypes.party.PartyIdentifier;
import dev.archetypes.party.PartySignature;
import dev.archetypes.rule.RuleOverride;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/** Rule sets saved from the rule playground, against the database. */
@DataJpaTest
@Import(SavedRuleSets.class)
class SavedRuleSetsTest {

    private static final Instant T = Instant.parse("2026-12-23T09:00:00Z");

    @Autowired
    SavedRuleSets saved;

    @Autowired
    TestEntityManager entities;

    private static RuleSet set(String name, String condition) {
        return RuleSet.of(name, RuleParser.parse("r", condition));
    }

    private void reload() {
        entities.flush();
        entities.clear();
    }

    @Test
    @DisplayName("a saved rule set comes back the same, with its literals and overrides")
    void savesAndReopensARuleSetWithItsOverrides() {
        RuleSet ruleSet = RuleSet.of("trial", RuleParser.parse("early", "orderDate < @2027-01-01T00:00:00Z"),
                RuleParser.parse("big", "quantityOrdered >= -2.50")).withRuleOverride(new RuleOverride("big", true,
                "regular customer", T, new PartySignature(new PartyIdentifier("clerk"), T, null, null), List.of()));

        SavedRuleSets.Saved stored = saved.save(ruleSet);
        reload();

        SavedRuleSets.Saved found = saved.find(stored.id()).orElseThrow();
        assertThat(found.ruleSet()).isEqualTo(ruleSet);
        assertThat(found.name()).isEqualTo("trial");
        assertThat(found.savedAt()).isNotNull();
    }

    @Test
    @DisplayName("the two examples are there from the start, listed by name with what's saved")
    void seedsTheTwoExamplesAndListsByName() {
        saved.save(set("a first one", "isMember"));
        reload();

        assertThat(saved.list()).extracting(SavedRuleSets.Saved::name)
                .containsExactly("a first one", "volume discount", "weekday member");
        RuleSet volume = saved.list().get(1).ruleSet();
        assertThat(volume).isEqualTo(RuleSet.of("volume discount",
                RuleParser.parse("tenOrMore", "quantityOrdered >= 10")));
        RuleSet weekday = saved.list().get(2).ruleSet();
        assertThat(weekday).isEqualTo(RuleSet.of("weekday member",
                RuleParser.parse("member", "isMember AND NOT isWeekend"),
                RuleParser.parse("early", "orderDate < @2027-01-01T00:00:00Z")));
    }

    @Test
    @DisplayName("a second rule set with a saved name is refused")
    void refusesASecondSetWithTheSameName() {
        assertThatThrownBy(() -> saved.save(set("volume discount", "isMember")))
                .isInstanceOf(RuleSetNameTakenException.class)
                .hasMessage("a rule set named volume discount is already saved");
    }

    @Test
    @DisplayName("a saved rule set is replaced, but not renamed onto another's name")
    void replacesAndRefusesARenameOntoAnotherName() {
        SavedRuleSets.Saved stored = saved.save(set("mine", "isMember"));
        reload();

        SavedRuleSets.Saved renamed = saved.replace(stored.id(), set("still mine", "NOT isMember"));
        reload();
        assertThat(saved.find(stored.id()).orElseThrow().ruleSet()).isEqualTo(set("still mine", "NOT isMember"));
        assertThat(renamed.id()).isEqualTo(stored.id());

        SavedRuleSets.Saved same = saved.replace(stored.id(), set("still mine", "isMember"));
        assertThat(same.name()).isEqualTo("still mine");
        assertThatThrownBy(() -> saved.replace(stored.id(), set("weekday member", "isMember")))
                .isInstanceOf(RuleSetNameTakenException.class)
                .hasMessage("a rule set named weekday member is already saved");
        assertThatThrownBy(() -> saved.replace("nope", set("x", "isMember")))
                .isInstanceOf(NoSuchElementException.class).hasMessage("no rule set nope");
    }

    @Test
    @DisplayName("a saved rule set is deleted; an unknown one can't be")
    void deletesAndRefusesUnknownIds() {
        SavedRuleSets.Saved stored = saved.save(set("gone soon", "isMember"));
        saved.delete(stored.id());
        reload();

        assertThat(saved.find(stored.id())).isEmpty();
        assertThatThrownBy(() -> saved.delete(stored.id())).isInstanceOf(NoSuchElementException.class)
                .hasMessage("no rule set " + stored.id());
    }

    @Test
    @DisplayName("nothing null is accepted")
    void refusesNulls() {
        assertThatThrownBy(() -> saved.save(null)).isInstanceOf(NullPointerException.class).hasMessage("ruleSet");
        assertThatThrownBy(() -> saved.replace("x", null)).isInstanceOf(NullPointerException.class)
                .hasMessage("ruleSet");
    }
}
