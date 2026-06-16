package com.example.featureflags.service;

import com.example.featureflags.domain.FlagDefinition;
import com.example.featureflags.exception.FlagNotFoundException;
import com.example.featureflags.repository.FlagRepository;
import com.github.benmanes.caffeine.cache.Cache;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-through cache for {@link FlagDefinition} snapshots, keyed by flag name.
 *
 * <p>Evaluation reads go through {@link #get(String)} which serves from Caffeine and
 * only hits PostgreSQL on a miss. Writes (create/update/delete) must call
 * {@link #invalidate(String)} so the next read repopulates from the database.
 */
@Service
public class FlagCacheService {

    private static final Logger log = LoggerFactory.getLogger(FlagCacheService.class);

    private final Cache<String, FlagDefinition> cache;
    private final FlagRepository flagRepository;

    public FlagCacheService(Cache<String, FlagDefinition> flagDefinitionCache, FlagRepository flagRepository) {
        this.cache = flagDefinitionCache;
        this.flagRepository = flagRepository;
    }

    /**
     * Returns the flag definition, loading from the database on a cache miss.
     *
     * @throws FlagNotFoundException if no such flag exists (and the DB is reachable)
     */
    public FlagDefinition get(String name) {
        FlagDefinition cached = cache.getIfPresent(name);
        if (cached != null) {
            return cached;
        }
        FlagDefinition loaded = loadFromDatabase(name)
                .orElseThrow(() -> new FlagNotFoundException(name));
        cache.put(name, loaded);
        return loaded;
    }

    /**
     * Returns a cached snapshot without touching the database, if present.
     * Used for graceful degradation when the database is unavailable.
     */
    public Optional<FlagDefinition> peek(String name) {
        return Optional.ofNullable(cache.getIfPresent(name));
    }

    @Transactional(readOnly = true)
    public Optional<FlagDefinition> loadFromDatabase(String name) {
        return flagRepository.findByNameWithRules(name).map(FlagDefinition::from);
    }

    public void invalidate(String name) {
        log.debug("Invalidating cache for flag '{}'", name);
        cache.invalidate(name);
    }

    public void invalidateAll() {
        log.debug("Invalidating entire flag cache");
        cache.invalidateAll();
    }

    /**
     * Eagerly stores a definition (used after a write to warm the cache).
     */
    public void put(FlagDefinition definition) {
        cache.put(definition.name(), definition);
    }

    public long estimatedSize() {
        return cache.estimatedSize();
    }
}
