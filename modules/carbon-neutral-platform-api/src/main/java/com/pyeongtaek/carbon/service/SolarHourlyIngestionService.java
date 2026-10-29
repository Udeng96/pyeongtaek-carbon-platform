package com.pyeongtaek.carbon.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.carbon.utils.PtscClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Slf4j
@Service
public class SolarHourlyIngestionService {
    private final PtscClient client;
    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final Clock clock;

    @org.springframework.beans.factory.annotation.Autowired
    public SolarHourlyIngestionService(PtscClient client, NamedParameterJdbcTemplate jdbc,
                                      TransactionTemplate tx, ObjectMapper json) {
        this(client,jdbc,tx,json,Clock.system(ZoneId.of("Asia/Seoul")));
    }
    SolarHourlyIngestionService(PtscClient client, NamedParameterJdbcTemplate jdbc,
                               TransactionTemplate tx, ObjectMapper json, Clock clock) {
        this.client=client; this.jdbc=jdbc; this.tx=tx; this.json=json; this.clock=clock;
    }

    static final String REGISTER = """
        INSERT INTO g1.krems_hourly_expected_plant(plant_seq,active_from)
        SELECT p.plant_seq, coalesce(min(h.sum_dt)::date, CAST(:today AS date))
        FROM g1.krems_plant p LEFT JOIN g1.krems_stat_hourly h ON h.plant_seq=p.plant_seq
        WHERE upper(p.energy_src)='PV' GROUP BY p.plant_seq
        ON CONFLICT(plant_seq) DO UPDATE SET active_from=least(
            g1.krems_hourly_expected_plant.active_from,excluded.active_from)
        """;

    public void refreshExpectedPlants() {
        jdbc.update(REGISTER,Map.of("today",LocalDate.now(clock)));
    }

    public synchronized void sync(LocalDate day) {
        var now=LocalDateTime.now(clock);
        if (day.isAfter(now.toLocalDate())) throw new IllegalArgumentException("Future date");
        refreshExpectedPlants();
        // This record commits before network access, so an interrupted process remains retryable.
        jdbc.update("""
            INSERT INTO g1.krems_hourly_sync_status(sync_date,status,attempts,last_attempt_at)
            VALUES(:day,'RUNNING',1,:now)
            ON CONFLICT(sync_date) DO UPDATE SET status='RUNNING',
              attempts=g1.krems_hourly_sync_status.attempts+1,last_attempt_at=:now
            """,Map.of("day",day,"now",now));
        try {
            var source=fetchPages(day.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)+"00");
            // Historical responses establish earlier activity, but never invent operation before first evidence.
            var observed=new HashSet<Integer>();
            for (var row:source) {
                try {
                    var timestamp=LocalDateTime.parse(row.get("sum_dt").toString().replace(' ','T'));
                    int plant=new BigDecimal(row.get("plant_seq").toString()).intValueExact();
                    if(timestamp.toLocalDate().equals(day)) observed.add(plant);
                } catch(RuntimeException ignored) { /* rejected and recorded by validation */ }
            }
            if(!observed.isEmpty()) jdbc.update("""
                UPDATE g1.krems_hourly_expected_plant SET active_from=least(active_from,:day)
                WHERE plant_seq IN (:plants)
                """,Map.of("day",day,"plants",observed));
            var expected=new HashSet<>(jdbc.queryForList("""
                SELECT plant_seq FROM g1.krems_hourly_expected_plant WHERE active_from<=:day
                """,Map.of("day",day),Integer.class));
            var counters=new HashMap<SolarHourlyQuality.Key,BigDecimal>();
            for(var row:jdbc.queryForList("""
                SELECT plant_seq,sum_dt,pow_accum_gen FROM g1.krems_stat_hourly
                WHERE sum_dt>=:start AND sum_dt<:end AND pow_accum_gen IS NOT NULL
                """,Map.of("start",day.atStartOfDay().minusHours(1),"end",day.plusDays(1).atStartOfDay()))) {
                counters.put(new SolarHourlyQuality.Key(((Number)row.get("plant_seq")).intValue(),
                    ((java.sql.Timestamp)row.get("sum_dt")).toLocalDateTime()),(BigDecimal)row.get("pow_accum_gen"));
            }
            int hours=24;
            if(day.equals(now.toLocalDate())) {
                hours=now.getHour(); // All finished hours are expected, including a wholly missing last hour.
                for(var row:source) {
                    try {
                        var time=LocalDateTime.parse(row.get("sum_dt").toString().replace(' ','T'));
                        if(time.toLocalDate().equals(day) && time.getHour()<=now.getHour())
                            hours=Math.max(hours,time.getHour()+1);
                    } catch(RuntimeException ignored) { }
                }
            }
            var result=SolarHourlyQuality.check(day,hours,expected,source,counters);
            tx.executeWithoutResult(status -> {
                // Serialize merge/status changes across server instances as well as local workers.
                jdbc.queryForList("SELECT pg_advisory_xact_lock(61703, :dayKey)",Map.of("dayKey",(int)day.toEpochDay()));
                merge(result.accepted());
                record(day,result.status(),result.expected(),result.received(),result.missing(),result.invalid(),result.details());
            });
            if ("SUCCESS".equals(result.status())) {
                log.debug("[SolarQuality] {} {}: 수신 {}/{}, 누락 {}, 이상 {}",day,result.status(),
                    result.received(),result.expected(),result.missing(),result.invalid());
            } else {
                log.warn("[SolarQuality] {} {}: 수신 {}/{}, 누락 {}, 이상 {}",day,result.status(),
                    result.received(),result.expected(),result.missing(),result.invalid());
            }
        } catch(Exception e) {
            record(day,"FAILED",0,0,0,0,Map.of("reason","FETCH_OR_STORE_FAILED","errorType",e.getClass().getSimpleName()));
            log.error("[SolarQuality] {} 실패 — 기존 데이터 보존, 재시도 대상 유지",day,e);
        }
    }

    List<Map<String,Object>> fetchPages(String date) {
        var rows=new ArrayList<Map<String,Object>>();
        int total=-1;
        for(int pageNo=0;;pageNo++) {
            if(Thread.currentThread().isInterrupted()) throw new IllegalStateException("Interrupted");
            var page=client.getKremsStats("ho","pv",date,pageNo,200);
            if(page==null || page.getList()==null) throw new IllegalStateException("Missing page");
            if(total<0) total=page.getTotalCnt();
            if(total!=page.getTotalCnt()) throw new IllegalStateException("Source count changed");
            rows.addAll(page.getList());
            if(rows.size()==total) return rows;
            if(page.getList().isEmpty() || rows.size()>total) throw new IllegalStateException("Incomplete pages");
        }
    }

    private static final List<String> NUMERIC_COLUMNS=List.of("modem_seq","cid_seq","pow_gen","pow_accum_gen","pv_volt","pv_ampe","pv_pow","cur_pow",
        "factor","frequency","out_volt","out_ampe","line_volt_rs","line_volt_st","line_volt_tr","line_amp_r","line_amp_s","line_amp_t");
    void merge(List<Map<String,Object>> rows) {
        if(rows.isEmpty()) return;
        var batch=new ArrayList<Map<String,Object>>();
        for(var row:rows) {
            var params=new HashMap<String,Object>();
            params.put("plant_seq",row.get("plant_seq")); params.put("sum_dt",row.get("sum_dt"));
            for(String col:NUMERIC_COLUMNS) {
                // Optional telemetry cannot erase an existing reading when absent or malformed.
                try { params.put(col,SolarHourlyQuality.decimal(row.get(col))); }
                catch(RuntimeException e) { params.put(col,null); }
            }
            var phase=row.get("phase_type");
            params.put("phase_type",phase != null && phase.toString().length()<=5 ? phase.toString() : null);
            try { params.put("cr_dt",row.get("cr_dt")==null ? null : LocalDateTime.parse(row.get("cr_dt").toString().replace(' ','T'))); }
            catch(RuntimeException e) { params.put("cr_dt",null); }
            batch.add(params);
        }
        var columnsToWrite=new ArrayList<>(NUMERIC_COLUMNS);
        columnsToWrite.addAll(List.of("phase_type","cr_dt"));
        String columns=String.join(",",columnsToWrite);
        String placeholders=String.join(",",columnsToWrite.stream().map(c->":"+c).toList());
        String updates=String.join(",",columnsToWrite.stream().map(c->c+"=coalesce(excluded."+c+",g1.krems_stat_hourly."+c+")").toList());
        jdbc.batchUpdate("INSERT INTO g1.krems_stat_hourly(plant_seq,sum_dt,"+columns+",synced_at) VALUES(:plant_seq,:sum_dt,"+
            placeholders+",localtimestamp) ON CONFLICT(plant_seq,sum_dt) DO UPDATE SET "+updates+",synced_at=localtimestamp",
            batch.toArray(Map[]::new));
    }

    void record(LocalDate day,String status,int expected,int received,int missing,int invalid,Map<String,Object> details) {
        try {
            jdbc.update("""
                UPDATE g1.krems_hourly_sync_status SET status=:status,expected_cells=:expected,
                  received_cells=:received,missing_cells=:missing,invalid_cells=:invalid,details=CAST(:details AS jsonb),
                  last_success_at=CASE WHEN :status='SUCCESS' THEN localtimestamp ELSE last_success_at END
                WHERE sync_date=:day
                """,Map.of("day",day,"status",status,"expected",expected,"received",received,
                    "missing",missing,"invalid",invalid,"details",json.writeValueAsString(details)));
        } catch(JsonProcessingException e) { throw new IllegalStateException(e); }
    }
}
