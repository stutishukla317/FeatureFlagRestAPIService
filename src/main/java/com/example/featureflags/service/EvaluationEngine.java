package com.example.featureflags.service;

import com.example.featureflags.domain.EvaluationContext;
import com.example.featureflags.domain.EvaluationRule;
import com.example.featureflags.domain.FlagDefinition;
import com.example.featureflags.domain.FlagState;
import com.example.featureflags.dto.EvaluationResponse;
import com.example.featureflags.dto.EvaluationResponse.EvaluationReason;
import org.springframework.stereotype.Component;

/**
 * Pure, side-effect-free evaluation of a {@link FlagDefinition} against a context.
 *
 * <p>Resolution order:
 * <ol>
 *   <li>If the flag is disabled (kill-switch) -&gt; OFF.</li>
 *   <li>Walk rules in ascending priority; the first rule whose conditions match
 *       (and whose rollout the user falls inside, if configured) wins.</li>
 *   <li>Otherwise fall back to the flag's default state.</li>
 * </ol>
 */
@Component
public class EvaluationEngine {

    private final RolloutHasher rolloutHasher;

    public EvaluationEngine(RolloutHasher rolloutHasher) {
        this.rolloutHasher = rolloutHasher;
    }

    public EvaluationResponse evaluate(FlagDefinition flag, EvaluationContext context) {
        if (!flag.enabled()) {
            return EvaluationResponse.of(flag.name(), FlagState.OFF, EvaluationReason.FLAG_DISABLED,
                    "Flag is disabled; short-circuited to OFF");
        }

        for (EvaluationRule rule : flag.rules()) {
            if (!rule.conditionsMatch(context)) {
                continue;
            }
            if (rule.hasRollout()
                    && !rolloutHasher.isInRollout(flag.name(), context.userId(), rule.rolloutPercentage())) {
                continue;
            }
            return EvaluationResponse.of(flag.name(), rule.state(), EvaluationReason.RULE_MATCH,
                    describe(rule));
        }

        return EvaluationResponse.of(flag.name(), flag.defaultState(), EvaluationReason.DEFAULT,
                "No rule matched; using default state");
    }

    private String describe(EvaluationRule rule) {
        StringBuilder sb = new StringBuilder("Matched rule with priority ").append(rule.priority());
        if (rule.description() != null && !rule.description().isBlank()) {
            sb.append(" (").append(rule.description()).append(")");
        }
        if (rule.hasRollout()) {
            sb.append(" within ").append(rule.rolloutPercentage()).append("% rollout");
        }
        return sb.toString();
    }
}
