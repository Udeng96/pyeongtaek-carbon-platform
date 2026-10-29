package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.dto.common.PagedResult;
import com.pyeongtaek.carbon.dto.krems.ResPlant;
import com.pyeongtaek.carbon.entity.krems.KremsStatDaily;
import com.pyeongtaek.carbon.entity.krems.KremsStatHourly;
import com.pyeongtaek.carbon.entity.krems.KremsStatMonthly;
import com.pyeongtaek.carbon.repository.krems.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class KremsService {

    private final KremsPlantRepository kremsPlantRepo;
    private final KremsStatHourlyRepository kremsStatHourlyRepo;
    private final KremsStatDailyRepository kremsStatDailyRepo;
    private final KremsStatMonthlyRepository kremsStatMonthlyRepo;

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public PagedResult<ResPlant> getPlants(int pageNo, int pageSize) {
        var all = kremsPlantRepo.findAll();
        int total = all.size();
        int from = pageNo * pageSize;
        List<ResPlant> page = (from >= total) ? List.of() :
            all.subList(from, Math.min(from + pageSize, total)).stream()
               .map(e -> new ResPlant(e.getPlantSeq(), null, e.getPlantNm(), e.getAddr(),
                                      e.getAddrDetail(), str(e.getLatitude()), str(e.getLongitude()),
                                      e.getEmail(), e.getPlanNo(), e.getEnergySrc(), e.getEnergyType()))
               .toList();
        return new PagedResult<>(total, page);
    }

    public PagedResult<Map<String, Object>> getStat(String period, String type, String searchDate, int pageNo, int pageSize) {
        List<Map<String, Object>> all = switch (period) {
            case "ho" -> {
                LocalDateTime start = LocalDateTime.parse(searchDate + "00",
                        DateTimeFormatter.ofPattern("yyyyMMddHHmm"));
                yield kremsStatHourlyRepo.findByDateRange(start, start.plusHours(1))
                        .stream().map(this::toMap).toList();
            }
            case "da" -> {
                LocalDateTime start = LocalDate.parse(searchDate,
                        DateTimeFormatter.ofPattern("yyyyMMdd")).atStartOfDay();
                yield kremsStatDailyRepo.findByDateRange(start, start.plusDays(1))
                        .stream().map(this::toMap).toList();
            }
            case "mo" -> {
                LocalDateTime start = LocalDate.parse(searchDate + "01",
                        DateTimeFormatter.ofPattern("yyyyMMdd")).atStartOfDay();
                yield kremsStatMonthlyRepo.findByDateRange(start, start.plusMonths(1))
                        .stream().map(this::toMap).toList();
            }
            default -> List.of();
        };
        int total = all.size();
        int from = pageNo * pageSize;
        List<Map<String, Object>> page = (from >= total) ? List.of() :
                all.subList(from, Math.min(from + pageSize, total));
        return new PagedResult<>(total, page);
    }

    private Map<String, Object> toMap(KremsStatHourly e) {
        return kremsMap(e.getPlantSeq(), e.getModemSeq(), e.getCidSeq(), e.getSumDt(),
                e.getPhaseType(), e.getPowGen(), e.getPowAccumGen(), e.getPvVolt(), e.getPvAmpe(),
                e.getPvPow(), e.getCurPow(), e.getFactor(), e.getFrequency(), e.getOutVolt(),
                e.getOutAmpe(), e.getLineVoltRs(), e.getLineVoltSt(), e.getLineVoltTr(),
                e.getLineAmpR(), e.getLineAmpS(), e.getLineAmpT(), e.getCrDt());
    }

    private Map<String, Object> toMap(KremsStatDaily e) {
        return kremsMap(e.getPlantSeq(), e.getModemSeq(), e.getCidSeq(), e.getSumDt(),
                e.getPhaseType(), e.getPowGen(), e.getPowAccumGen(), e.getPvVolt(), e.getPvAmpe(),
                e.getPvPow(), e.getCurPow(), e.getFactor(), e.getFrequency(), e.getOutVolt(),
                e.getOutAmpe(), e.getLineVoltRs(), e.getLineVoltSt(), e.getLineVoltTr(),
                e.getLineAmpR(), e.getLineAmpS(), e.getLineAmpT(), e.getCrDt());
    }

    private Map<String, Object> toMap(KremsStatMonthly e) {
        return kremsMap(e.getPlantSeq(), e.getModemSeq(), e.getCidSeq(), e.getSumDt(),
                e.getPhaseType(), e.getPowGen(), e.getPowAccumGen(), e.getPvVolt(), e.getPvAmpe(),
                e.getPvPow(), e.getCurPow(), e.getFactor(), e.getFrequency(), e.getOutVolt(),
                e.getOutAmpe(), e.getLineVoltRs(), e.getLineVoltSt(), e.getLineVoltTr(),
                e.getLineAmpR(), e.getLineAmpS(), e.getLineAmpT(), e.getCrDt());
    }

    private Map<String, Object> kremsMap(Integer plantSeq, Integer modemSeq, Integer cidSeq,
            LocalDateTime sumDt, String phaseType, Object powGen, Object powAccumGen,
            Object pvVolt, Object pvAmpe, Object pvPow, Object curPow, Object factor,
            Object frequency, Object outVolt, Object outAmpe, Object lineVoltRs,
            Object lineVoltSt, Object lineVoltTr, Object lineAmpR, Object lineAmpS,
            Object lineAmpT, LocalDateTime crDt) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("plant_seq", plantSeq);
        m.put("modem_seq", modemSeq);
        m.put("cid_seq", cidSeq);
        m.put("sum_dt", sumDt != null ? sumDt.format(DT_FMT) : null);
        m.put("phase_type", phaseType);
        m.put("pow_gen", powGen);
        m.put("pow_accum_gen", powAccumGen);
        m.put("pv_volt", pvVolt);
        m.put("pv_ampe", pvAmpe);
        m.put("pv_pow", pvPow);
        m.put("cur_pow", curPow);
        m.put("factor", factor);
        m.put("frequency", frequency);
        m.put("out_volt", outVolt);
        m.put("out_ampe", outAmpe);
        m.put("line_volt_rs", lineVoltRs);
        m.put("line_volt_st", lineVoltSt);
        m.put("line_volt_tr", lineVoltTr);
        m.put("line_amp_r", lineAmpR);
        m.put("line_amp_s", lineAmpS);
        m.put("line_amp_t", lineAmpT);
        m.put("cr_dt", crDt != null ? crDt.format(DT_FMT) : null);
        return m;
    }

    private Map<String, Object> projectionToMap(KremsStatHourlyRepository.PlantPowGenProjection p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("plant_seq", p.getPlantSeq());
        m.put("pow_gen", p.getPowGen());
        return m;
    }

    private String str(Object o) {
        return o != null ? o.toString() : null;
    }
}
