package dev.archetypes.example.kitchen;

import static org.assertj.core.api.Assertions.assertThat;

import dev.archetypes.rule.RuleContext;
import dev.archetypes.rule.RuleParser;
import dev.archetypes.rule.RuleSet;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** How a refused sign-off names the requirements that failed. */
class FailedRulesTest {

    @Test
    void namesOnlyTheFailedRulesWithTheFactsEachRead() {
        RuleSet requirements = RuleSet.of("sign-off requirements",
                RuleParser.parse("supervisor", "supervisor"),
                RuleParser.parse("trained", "foodSafetyLevel >= 2"),
                RuleParser.parse("experienced", "yearsInKitchens >= minimumYears"));
        RuleContext facts = RuleContext.named("capabilities").withProposition("supervisor", true)
                .withVariable("foodSafetyLevel", BigDecimal.ONE).withVariable("yearsInKitchens", BigDecimal.ZERO)
                .withVariable("minimumYears", BigDecimal.ONE);

        assertThat(Runs.failedRules(requirements.explain(facts)))
                .isEqualTo("trained (foodSafetyLevel), experienced (yearsInKitchens, minimumYears)");
    }
}
