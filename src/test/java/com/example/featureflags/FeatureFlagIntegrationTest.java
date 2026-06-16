package com.example.featureflags;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.featureflags.domain.ConditionOperator;
import com.example.featureflags.domain.ContextAttribute;
import com.example.featureflags.domain.FlagState;
import com.example.featureflags.dto.ConditionDto;
import com.example.featureflags.dto.EvaluationRequest;
import com.example.featureflags.dto.EvaluationResponse;
import com.example.featureflags.dto.EvaluationResponse.EvaluationReason;
import com.example.featureflags.dto.FlagRequest;
import com.example.featureflags.dto.FlagResponse;
import com.example.featureflags.dto.RuleDto;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;

/**
 * Full-stack HTTP test (controller -> service -> cache -> repository) backed by an
 * in-memory H2 database in PostgreSQL-compatibility mode. Verifies CRUD, validation,
 * evaluation, and that updates are reflected immediately (cache invalidation).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:featureflags;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class FeatureFlagIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    private String base() {
        return "/api/v1/flags";
    }

    @Test
    @DisplayName("create -> evaluate (rule + default) -> update reflects immediately -> delete")
    void fullLifecycle() {
        FlagRequest create = new FlagRequest(
                "checkout-v2",
                "redesigned checkout",
                FlagState.OFF,
                true,
                List.of(new RuleDto(
                        10,
                        "premium users",
                        FlagState.ON,
                        null,
                        List.of(new ConditionDto(
                                ContextAttribute.SUBSCRIPTION_TIER,
                                ConditionOperator.IN,
                                List.of("PREMIUM"))))));

        ResponseEntity<FlagResponse> created = rest.postForEntity(base(), create, FlagResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).isNotNull();
        assertThat(created.getBody().name()).isEqualTo("checkout-v2");

        // Premium user matches the rule -> ON
        EvaluationResponse premium = evaluate("checkout-v2",
                new EvaluationRequest("u1", "PREMIUM", "US"));
        assertThat(premium.state()).isEqualTo(FlagState.ON);
        assertThat(premium.reason()).isEqualTo(EvaluationReason.RULE_MATCH);

        // Free user falls through to the default -> OFF
        EvaluationResponse free = evaluate("checkout-v2",
                new EvaluationRequest("u2", "FREE", "US"));
        assertThat(free.state()).isEqualTo(FlagState.OFF);
        assertThat(free.reason()).isEqualTo(EvaluationReason.DEFAULT);

        // Update the default to ON; cache must be invalidated so the next eval sees it.
        FlagRequest update = new FlagRequest(
                "checkout-v2", "redesigned checkout", FlagState.ON, true, List.of());
        rest.put(base() + "/checkout-v2", update);

        EvaluationResponse afterUpdate = evaluate("checkout-v2",
                new EvaluationRequest("u2", "FREE", "US"));
        assertThat(afterUpdate.state())
                .as("update should be visible immediately after cache invalidation")
                .isEqualTo(FlagState.ON);

        ResponseEntity<Void> deleted = rest.exchange(
                base() + "/checkout-v2",
                org.springframework.http.HttpMethod.DELETE,
                null,
                Void.class);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    @DisplayName("invalid evaluation payload returns 400 with field violations")
    void validationError() {
        ResponseEntity<String> response = rest.postForEntity(
                base() + "/whatever/evaluate",
                new EvaluationRequest("", null, null),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("userId");
    }

    @Test
    @DisplayName("evaluating an unknown flag returns 404")
    void unknownFlag() {
        ResponseEntity<String> response = rest.postForEntity(
                base() + "/does-not-exist/evaluate",
                new EvaluationRequest("u1", "FREE", "US"),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private EvaluationResponse evaluate(String flag, EvaluationRequest request) {
        return rest.postForEntity(base() + "/" + flag + "/evaluate", request, EvaluationResponse.class)
                .getBody();
    }
}
