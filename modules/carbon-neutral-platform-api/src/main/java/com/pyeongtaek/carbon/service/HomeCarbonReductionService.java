package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.repository.petlang.PetlangCollectionMonthlyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** Stored G1 PV and G4 reductions from January 1 through the selected year's cutoff. */
@Service
@RequiredArgsConstructor
public class HomeCarbonReductionService {
    private final NamedParameterJdbcTemplate jdbc;
    private final PetlangCollectionMonthlyRepository pet;

    // Annual home totals use stored monthly rows only, including no daily/hourly fallback.
    static final String SOLAR_SQL = """
        SELECT sum(h.carbon_reduction_tco2eq)
        FROM g1.krems_stat_monthly h JOIN g1.krems_plant p USING(plant_seq)
        WHERE upper(p.energy_src)='PV' AND p.addr ~ '(^|[[:space:]])평택시([[:space:]]|$)'
          AND h.sum_dt >= :start AND h.sum_dt < :end
        """;

    @Transactional(readOnly=true)
    public Map<String,Object> get(Integer requestedYear) {
        var today=HomeYear.today();
        int year=HomeYear.resolve(requestedYear,today);
        var start=java.time.LocalDate.of(year,1,1);
        var end=HomeYear.endDate(year,today);
        BigDecimal solar=jdbc.queryForObject(SOLAR_SQL,Map.of("start",start.atStartOfDay(),
                "end",end.plusDays(1).atStartOfDay(),"cutoff",end),BigDecimal.class);
        BigDecimal reuse=(BigDecimal)pet.totals(year + "01",year + "12").get("carbon_reduction_tco2eq");
        var r=new LinkedHashMap<String,Object>();
        r.put("year",year); r.put("fromDate",start); r.put("toDate",end);
        r.put("unit","tCO2eq"); r.put("solarReduction",solar); r.put("reuseReduction",reuse);
        r.put("value",solar==null ? reuse : reuse==null ? solar : solar.add(reuse));
        r.put("status",solar==null && reuse==null ? "NO_DATA" : solar==null || reuse==null ? "PARTIAL" : "STORED");
        r.put("source","DB");
        r.put("reuseAggregation", "STORED_MONTHLY_SUM");
        return r;
    }
}
