package com.example.featureflags.service;

import com.example.featureflags.domain.FlagDefinition;
import com.example.featureflags.dto.ConditionDto;
import com.example.featureflags.dto.FlagRequest;
import com.example.featureflags.dto.RuleDto;
import com.example.featureflags.entity.ConditionEntity;
import com.example.featureflags.entity.FlagEntity;
import com.example.featureflags.entity.RuleEntity;
import com.example.featureflags.exception.FlagAlreadyExistsException;
import com.example.featureflags.exception.FlagNotFoundException;
import com.example.featureflags.repository.FlagRepository;
import java.util.LinkedHashSet;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CRUD operations for feature flags. Every mutating operation invalidates the
 * cache entry for the affected flag so evaluations pick up the change immediately.
 */
@Service
public class FlagService {

    private static final Logger log = LoggerFactory.getLogger(FlagService.class);

    private final FlagRepository flagRepository;
    private final FlagCacheService cacheService;

    public FlagService(FlagRepository flagRepository, FlagCacheService cacheService) {
        this.flagRepository = flagRepository;
        this.cacheService = cacheService;
    }

    @Transactional(readOnly = true)
    public List<FlagEntity> list() {
        return flagRepository.findAllWithRules();
    }

    @Transactional(readOnly = true)
    public FlagEntity get(String name) {
        return flagRepository.findByNameWithRules(name)
                .orElseThrow(() -> new FlagNotFoundException(name));
    }

    @Transactional
    public FlagEntity create(FlagRequest request) {
        if (flagRepository.existsByName(request.name())) {
            throw new FlagAlreadyExistsException(request.name());
        }
        FlagEntity entity = new FlagEntity();
        entity.setName(request.name());
        applyRequest(entity, request);
        FlagEntity saved = flagRepository.save(entity);
        warmCache(saved);
        log.info("Created flag '{}'", saved.getName());
        return saved;
    }

    @Transactional
    public FlagEntity update(String name, FlagRequest request) {
        FlagEntity entity = flagRepository.findByNameWithRules(name)
                .orElseThrow(() -> new FlagNotFoundException(name));
        applyRequest(entity, request);
        FlagEntity saved = flagRepository.save(entity);
        // Invalidate first to avoid any race where a reader repopulates stale data.
        cacheService.invalidate(name);
        warmCache(saved);
        log.info("Updated flag '{}'; cache invalidated", name);
        return saved;
    }

    @Transactional
    public void delete(String name) {
        FlagEntity entity = flagRepository.findByName(name)
                .orElseThrow(() -> new FlagNotFoundException(name));
        flagRepository.delete(entity);
        cacheService.invalidate(name);
        log.info("Deleted flag '{}'; cache invalidated", name);
    }

    private void warmCache(FlagEntity saved) {
        cacheService.put(FlagDefinition.from(saved));
    }

    /**
     * Applies the request to the entity, replacing rules/conditions wholesale.
     * The flag name is immutable after creation.
     */
    private void applyRequest(FlagEntity entity, FlagRequest request) {
        entity.setDescription(request.description());
        entity.setDefaultState(request.defaultState());
        entity.setEnabled(request.enabledOrDefault());

        entity.clearRules();
        for (RuleDto ruleDto : request.rules()) {
            entity.addRule(toRuleEntity(ruleDto));
        }
    }

    private RuleEntity toRuleEntity(RuleDto dto) {
        RuleEntity rule = new RuleEntity();
        rule.setPriority(dto.priority());
        rule.setDescription(dto.description());
        rule.setState(dto.state());
        rule.setRolloutPercentage(dto.rolloutPercentage());
        for (ConditionDto conditionDto : dto.conditions()) {
            rule.addCondition(toConditionEntity(conditionDto));
        }
        return rule;
    }

    private ConditionEntity toConditionEntity(ConditionDto dto) {
        ConditionEntity condition = new ConditionEntity();
        condition.setAttribute(dto.attribute());
        condition.setOperator(dto.operator());
        condition.setValues(new LinkedHashSet<>(dto.values()));
        return condition;
    }
}
