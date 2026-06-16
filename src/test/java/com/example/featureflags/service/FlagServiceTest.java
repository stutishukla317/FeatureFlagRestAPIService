package com.example.featureflags.service;

import static com.example.featureflags.support.Entities.flagEntity;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.featureflags.domain.FlagDefinition;
import com.example.featureflags.domain.FlagState;
import com.example.featureflags.dto.FlagRequest;
import com.example.featureflags.dto.RuleDto;
import com.example.featureflags.entity.FlagEntity;
import com.example.featureflags.exception.FlagAlreadyExistsException;
import com.example.featureflags.exception.FlagNotFoundException;
import com.example.featureflags.repository.FlagRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FlagServiceTest {

    @Mock
    private FlagRepository repository;

    @Mock
    private FlagCacheService cacheService;

    @InjectMocks
    private FlagService service;

    private FlagRequest request(FlagState defaultState, List<RuleDto> rules) {
        return new FlagRequest("my-flag", "desc", defaultState, true, rules);
    }

    @Test
    @DisplayName("create warms the cache with the new definition")
    void createWarmsCache() {
        when(repository.existsByName("my-flag")).thenReturn(false);
        when(repository.save(any(FlagEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(request(FlagState.OFF, List.of()));

        verify(cacheService, times(1)).put(any(FlagDefinition.class));
    }

    @Test
    @DisplayName("create on existing name throws and never touches the cache")
    void createDuplicateThrows() {
        when(repository.existsByName("my-flag")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(FlagState.OFF, List.of())))
                .isInstanceOf(FlagAlreadyExistsException.class);

        verify(cacheService, never()).put(any());
        verify(cacheService, never()).invalidate(any());
    }

    @Test
    @DisplayName("update invalidates the cache for the flag")
    void updateInvalidatesCache() {
        FlagEntity existing = flagEntity("my-flag", FlagState.OFF, true);
        when(repository.findByNameWithRules("my-flag")).thenReturn(Optional.of(existing));
        when(repository.save(any(FlagEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        service.update("my-flag", request(FlagState.ON, List.of()));

        verify(cacheService, times(1)).invalidate("my-flag");
        verify(cacheService, times(1)).put(any(FlagDefinition.class));
    }

    @Test
    @DisplayName("update on missing flag throws")
    void updateMissingThrows() {
        when(repository.findByNameWithRules("my-flag")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update("my-flag", request(FlagState.ON, List.of())))
                .isInstanceOf(FlagNotFoundException.class);

        verify(cacheService, never()).invalidate(any());
    }

    @Test
    @DisplayName("delete removes the entity and invalidates the cache")
    void deleteInvalidatesCache() {
        FlagEntity existing = flagEntity("my-flag", FlagState.OFF, true);
        when(repository.findByName("my-flag")).thenReturn(Optional.of(existing));

        service.delete("my-flag");

        verify(repository, times(1)).delete(existing);
        verify(cacheService, times(1)).invalidate("my-flag");
    }
}
