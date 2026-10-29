package com.pyeongtaek.carbon.repository.petlang;

import com.pyeongtaek.carbon.entity.petlang.PetlangCollectionDaily;
import com.pyeongtaek.carbon.entity.petlang.PetlangCollectionDailyId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PetlangCollectionDailyRepository
        extends JpaRepository<PetlangCollectionDaily, PetlangCollectionDailyId> {

    List<PetlangCollectionDaily> findByMachineCodeInAndCollectionDateBetween(
            List<String> machineCodes, LocalDate from, LocalDate to);

    @Query("SELECT COALESCE(SUM(d.totalQuantity), 0) FROM PetlangCollectionDaily d " +
           "WHERE d.machineCode = :machineCode AND d.collectionDate >= :from")
    long sumQuantitySince(@Param("machineCode") String machineCode, @Param("from") LocalDate from);

    /** 이미 적재된 수거일 목록 — 기동 시 빠진 날짜를 가려내는 데 쓴다 */
    @Query("SELECT DISTINCT d.collectionDate FROM PetlangCollectionDaily d WHERE d.collectionDate >= :from")
    List<LocalDate> findDistinctCollectionDatesSince(@Param("from") LocalDate from);
}
