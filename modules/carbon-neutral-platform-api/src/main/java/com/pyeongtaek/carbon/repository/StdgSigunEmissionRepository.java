package com.pyeongtaek.carbon.repository;

import com.pyeongtaek.carbon.entity.StdgSigunEmission;
import com.pyeongtaek.carbon.entity.StdgSigunEmissionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface StdgSigunEmissionRepository extends JpaRepository<StdgSigunEmission, StdgSigunEmissionId> {

    List<StdgSigunEmission> findByStatYear(Short statYear);

    @Query("SELECT MAX(e.statYear) FROM StdgSigunEmission e")
    Short findMaxYear();
}