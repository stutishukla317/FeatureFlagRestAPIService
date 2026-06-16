package com.example.featureflags.entity;

import com.example.featureflags.domain.FlagState;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "rules")
public class RuleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false, fetch = jakarta.persistence.FetchType.LAZY)
    @JoinColumn(name = "flag_id", nullable = false)
    private FlagEntity flag;

    /**
     * Lower priority numbers evaluate first; the first matching rule wins.
     */
    @Column(nullable = false)
    private int priority;

    @Column
    private String description;

    /**
     * State returned when this rule matches.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FlagState state = FlagState.ON;

    /**
     * Optional deterministic rollout percentage (0-100). When set, the rule only
     * matches if the user's hash bucket falls within the percentage.
     */
    @Column(name = "rollout_percentage")
    private Integer rolloutPercentage;

    @OneToMany(mappedBy = "rule", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ConditionEntity> conditions = new LinkedHashSet<>();

    public void addCondition(ConditionEntity condition) {
        condition.setRule(this);
        this.conditions.add(condition);
    }

    public UUID getId() {
        return id;
    }

    public FlagEntity getFlag() {
        return flag;
    }

    public void setFlag(FlagEntity flag) {
        this.flag = flag;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public FlagState getState() {
        return state;
    }

    public void setState(FlagState state) {
        this.state = state;
    }

    public Integer getRolloutPercentage() {
        return rolloutPercentage;
    }

    public void setRolloutPercentage(Integer rolloutPercentage) {
        this.rolloutPercentage = rolloutPercentage;
    }

    public Set<ConditionEntity> getConditions() {
        return conditions;
    }

    public void setConditions(Set<ConditionEntity> conditions) {
        this.conditions = conditions;
    }
}
