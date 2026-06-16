package com.example.featureflags.service;

import static com.example.featureflags.support.Flags.flag;
import static com.example.featureflags.support.Flags.disabled;
import static com.example.featureflags.support.Flags.regionEquals;
import static com.example.featureflags.support.Flags.rolloutRule;
import static com.example.featureflags.support.Flags.rule;
import static com.example.featureflags.support.Flags.tierIn;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.featureflags.domain.EvaluationContext;
import com.example.featureflags.domain.FlagDefinition;
import com.example.featureflags.domain.FlagState;
import com.example.featureflags.dto.EvaluationResponse;
import com.example.featureflags.dto.EvaluationResponse.EvaluationReason;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EvaluationEngineTest {

    private final EvaluationEngine engine = new EvaluationEngine(new RolloutHasher());

    private EvaluationContext context(String userId, String tier, String region) {
        return new EvaluationContext(userId, tier, region);
    }

    @Test
    @DisplayName("falls back to default state when no rule matches")
    void defaultWhenNoRuleMatches() {
        FlagDefinition def = flag("f", FlagState.OFF, rule(10, FlagState.ON, tierIn("PREMIUM")));

        EvaluationResponse result = engine.evaluate(def, context("u1", "FREE", "US"));

        assertThat(result.state()).isEqualTo(FlagState.OFF);
        assertThat(result.enabled()).isFalse();
        assertThat(result.reason()).isEqualTo(EvaluationReason.DEFAULT);
    }

    @Test
    @DisplayName("matching rule overrides the default state")
    void ruleMatchOverridesDefault() {
        FlagDefinition def = flag("f", FlagState.OFF, rule(10, FlagState.ON, tierIn("PREMIUM")));

        EvaluationResponse result = engine.evaluate(def, context("u1", "PREMIUM", "US"));

        assertThat(result.state()).isEqualTo(FlagState.ON);
        assertThat(result.reason()).isEqualTo(EvaluationReason.RULE_MATCH);
    }

    @Test
    @DisplayName("condition matching is case-insensitive")
    void caseInsensitiveMatching() {
        FlagDefinition def = flag("f", FlagState.OFF, rule(10, FlagState.ON, tierIn("premium")));

        EvaluationResponse result = engine.evaluate(def, context("u1", "PREMIUM", "US"));

        assertThat(result.state()).isEqualTo(FlagState.ON);
    }

    @Test
    @DisplayName("lowest priority number wins when multiple rules match")
    void priorityOrderingWins() {
        FlagDefinition def = flag("f", FlagState.OFF,
                rule(20, FlagState.OFF, regionEquals("US")),
                rule(10, FlagState.ON, regionEquals("US")));

        EvaluationResponse result = engine.evaluate(def, context("u1", "FREE", "US"));

        assertThat(result.state()).isEqualTo(FlagState.ON);
        assertThat(result.detail()).contains("priority 10");
    }

    @Test
    @DisplayName("all conditions in a rule must match (AND semantics)")
    void allConditionsMustMatch() {
        FlagDefinition def = flag("f", FlagState.OFF,
                rule(10, FlagState.ON, tierIn("PREMIUM"), regionEquals("EU")));

        assertThat(engine.evaluate(def, context("u1", "PREMIUM", "US")).state()).isEqualTo(FlagState.OFF);
        assertThat(engine.evaluate(def, context("u1", "PREMIUM", "EU")).state()).isEqualTo(FlagState.ON);
    }

    @Test
    @DisplayName("disabled flag short-circuits to OFF regardless of rules")
    void disabledFlagIsOff() {
        FlagDefinition def = disabled("f", FlagState.ON, rule(10, FlagState.ON));

        EvaluationResponse result = engine.evaluate(def, context("u1", "PREMIUM", "EU"));

        assertThat(result.state()).isEqualTo(FlagState.OFF);
        assertThat(result.reason()).isEqualTo(EvaluationReason.FLAG_DISABLED);
    }

    @Test
    @DisplayName("rule with no conditions acts as a catch-all override")
    void unconditionalRule() {
        FlagDefinition def = flag("f", FlagState.OFF, rule(10, FlagState.ON));

        assertThat(engine.evaluate(def, context("anyone", null, null)).state()).isEqualTo(FlagState.ON);
    }

    @Test
    @DisplayName("0% rollout never matches; 100% always matches")
    void rolloutBoundaries() {
        FlagDefinition zero = flag("f", FlagState.OFF, rolloutRule(10, FlagState.ON, 0));
        FlagDefinition hundred = flag("f", FlagState.OFF, rolloutRule(10, FlagState.ON, 100));

        assertThat(engine.evaluate(zero, context("u1", null, null)).state()).isEqualTo(FlagState.OFF);
        assertThat(engine.evaluate(hundred, context("u1", null, null)).state()).isEqualTo(FlagState.ON);
    }

    @Test
    @DisplayName("percentage rollout is deterministic for the same user")
    void rolloutIsDeterministic() {
        FlagDefinition def = flag("f", FlagState.OFF, rolloutRule(10, FlagState.ON, 50));
        EvaluationContext ctx = context("stable-user", null, null);

        FlagState first = engine.evaluate(def, ctx).state();
        for (int i = 0; i < 50; i++) {
            assertThat(engine.evaluate(def, ctx).state()).isEqualTo(first);
        }
    }

    @Test
    @DisplayName("percentage rollout exposes roughly the configured fraction of users")
    void rolloutDistributionIsApproximatelyCorrect() {
        FlagDefinition def = flag("rollout-flag", FlagState.OFF, rolloutRule(10, FlagState.ON, 30));

        int on = 0;
        int total = 20_000;
        for (int i = 0; i < total; i++) {
            if (engine.evaluate(def, context("user-" + i, null, null)).state() == FlagState.ON) {
                on++;
            }
        }
        double ratio = (double) on / total;
        assertThat(ratio).isBetween(0.27, 0.33);
    }

    @Test
    @DisplayName("rollout combines with conditions: only matching segment is bucketed")
    void rolloutWithConditions() {
        FlagDefinition def = flag("f", FlagState.OFF,
                rolloutRule(10, FlagState.ON, 100, regionEquals("EU")));

        assertThat(engine.evaluate(def, context("u1", null, "US")).state()).isEqualTo(FlagState.OFF);
        assertThat(engine.evaluate(def, context("u1", null, "EU")).state()).isEqualTo(FlagState.ON);
    }
}
