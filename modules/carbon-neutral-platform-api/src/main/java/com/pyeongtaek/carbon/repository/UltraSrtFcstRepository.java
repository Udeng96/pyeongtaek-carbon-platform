package com.pyeongtaek.carbon.repository;

import com.pyeongtaek.carbon.entity.UltraSrtFcst;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UltraSrtFcstRepository extends JpaRepository<UltraSrtFcst, String> {

    @Query("""
            SELECT f FROM UltraSrtFcst f
            WHERE f.nx = :nx AND f.ny = :ny
            ORDER BY f.baseDate DESC, f.baseTime DESC, f.fcstDate ASC, f.fcstTime ASC
            """)
    List<UltraSrtFcst> findLatest(@Param("nx") int nx, @Param("ny") int ny, Pageable pageable);
}