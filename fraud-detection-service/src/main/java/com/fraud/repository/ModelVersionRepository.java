package com.fraud.repository;

import com.fraud.entity.ModelVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ModelVersionRepository extends JpaRepository<ModelVersionEntity, Long> {
    Optional<ModelVersionEntity> findFirstByActiveTrueOrderByIdDesc();
}
