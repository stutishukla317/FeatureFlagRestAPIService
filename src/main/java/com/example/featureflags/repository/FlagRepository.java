package com.example.featureflags.repository;

import com.example.featureflags.entity.FlagEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FlagRepository extends JpaRepository<FlagEntity, UUID> {

    @EntityGraph(attributePaths = {"rules", "rules.conditions", "rules.conditions.values"})
    @Query("select f from FlagEntity f where f.name = :name")
    Optional<FlagEntity> findByNameWithRules(@Param("name") String name);

    @EntityGraph(attributePaths = {"rules", "rules.conditions", "rules.conditions.values"})
    @Query("select distinct f from FlagEntity f")
    List<FlagEntity> findAllWithRules();

    Optional<FlagEntity> findByName(String name);

    boolean existsByName(String name);
}
