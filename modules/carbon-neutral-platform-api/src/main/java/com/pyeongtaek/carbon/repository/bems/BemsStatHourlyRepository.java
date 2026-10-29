package com.pyeongtaek.carbon.repository.bems;

import com.pyeongtaek.carbon.entity.bems.BemsStatHourly;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface BemsStatHourlyRepository extends JpaRepository<BemsStatHourly, Long> {

    List<BemsStatHourly> findByValDateAndStatType(String valDate, String statType);

    @Query("select min(b.valDate) from BemsStatHourly b")
    String findFirstValDate();

    /** 월/연간 집계용 — valDate LIKE 'yyyyMM%' 또는 'yyyy%' */
    List<BemsStatHourly> findByValDateStartingWithAndStatType(String valDatePrefix, String statType);

    @Transactional
    @Modifying
    @Query("DELETE FROM BemsStatHourly b WHERE b.valDate = :valDate AND b.statType = :statType")
    void deleteByValDateAndStatType(String valDate, String statType);
}
