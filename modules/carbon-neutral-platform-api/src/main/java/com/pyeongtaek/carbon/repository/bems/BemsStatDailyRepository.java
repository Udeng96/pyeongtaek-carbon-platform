package com.pyeongtaek.carbon.repository.bems;

import com.pyeongtaek.carbon.entity.bems.BemsStatDaily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface BemsStatDailyRepository extends JpaRepository<BemsStatDaily, Long> {

    List<BemsStatDaily> findByValDateAndStatType(String valDate, String statType);

    @Transactional
    @Modifying
    @Query("DELETE FROM BemsStatDaily b WHERE b.valDate = :valDate AND b.statType = :statType")
    void deleteByValDateAndStatType(String valDate, String statType);
}
