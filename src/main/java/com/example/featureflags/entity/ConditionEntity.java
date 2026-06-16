package com.example.featureflags.entity;

import com.example.featureflags.domain.ConditionOperator;
import com.example.featureflags.domain.ContextAttribute;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "rule_conditions")
public class ConditionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id", nullable = false)
    private RuleEntity rule;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ContextAttribute attribute;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ConditionOperator operator;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "rule_condition_values", joinColumns = @JoinColumn(name = "condition_id"))
    @Column(name = "condition_value", nullable = false)
    private Set<String> values = new LinkedHashSet<>();

    public UUID getId() {
        return id;
    }

    public RuleEntity getRule() {
        return rule;
    }

    public void setRule(RuleEntity rule) {
        this.rule = rule;
    }

    public ContextAttribute getAttribute() {
        return attribute;
    }

    public void setAttribute(ContextAttribute attribute) {
        this.attribute = attribute;
    }

    public ConditionOperator getOperator() {
        return operator;
    }

    public void setOperator(ConditionOperator operator) {
        this.operator = operator;
    }

    public Set<String> getValues() {
        return values;
    }

    public void setValues(Set<String> values) {
        this.values = values;
    }
}
