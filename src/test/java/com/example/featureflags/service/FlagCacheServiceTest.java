package com.example.featureflags.service;

import static com.example.featureflags.support.Entities.flagEntity;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.featureflags.domain.FlagDefinition;
import com.example.featureflags.domain.FlagState;
import com.example.featureflags.entity.FlagEntity;
import com.example.featureflags.exception.FlagNotFoundException;
import com.example.featureflags.repository.FlagRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FlagCacheServiceTest {

    @Mock
    private FlagRepository repository;

    private Cache<String, FlagDefinition> cache;
    private FlagCacheService service;

    @BeforeEach
    void setUp() {
        cache = Caffeine.newBuilder().maximumSize(100).build();
        service = new FlagCacheService(cache, repository);
    }

    @Test
    @DisplayName("first read hits the DB; subsequent reads are served from cache")
    void readThroughCachesAfterFirstLoad() {
        FlagEntity entity = flagEntity("f", FlagState.OFF, true);
        when(repository.findByNameWithRules("f")).thenReturn(Optional.of(entity));

        FlagDefinition first = service.get("f");
        FlagDefinition second = service.get("f");
        FlagDefinition third = service.get("f");

        assertThat(first).isSameAs(second).isSameAs(third);
        verify(repository, times(1)).findByNameWithRules("f");
    }

    @Test
    @DisplayName("missing flag throws FlagNotFoundException")
    void missingFlagThrows() {
        when(repository.findByNameWithRules("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get("missing"))
                .isInstanceOf(FlagNotFoundException.class);
    }

    @Test
    @DisplayName("invalidate forces the next read to reload from the DB")
    void invalidateForcesReload() {
        when(repository.findByNameWithRules("f"))
                .thenReturn(Optional.of(flagEntity("f", FlagState.OFF, true)));

        service.get("f");
        service.invalidate("f");
        service.get("f");

        verify(repository, times(2)).findByNameWithRules("f");
    }

    @Test
    @DisplayName("peek returns cached value without touching the DB")
    void peekDoesNotTouchDb() {
        assertThat(service.peek("f")).isEmpty();

        when(repository.findByNameWithRules("f"))
                .thenReturn(Optional.of(flagEntity("f", FlagState.ON, true)));
        service.get("f");

        assertThat(service.peek("f")).isPresent();
        // Only the explicit get() hit the DB, not the two peeks.
        verify(repository, times(1)).findByNameWithRules("f");
    }

    @Test
    @DisplayName("put warms the cache so no DB read is needed")
    void putWarmsCache() {
        service.put(new FlagDefinition("warm", true, FlagState.ON, java.util.List.of()));

        FlagDefinition result = service.get("warm");

        assertThat(result.name()).isEqualTo("warm");
        verify(repository, times(0)).findByNameWithRules("warm");
    }
}
