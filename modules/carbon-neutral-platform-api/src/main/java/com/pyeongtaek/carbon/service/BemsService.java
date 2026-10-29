package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.dto.bems.ResComplex;
import com.pyeongtaek.carbon.dto.common.PagedResult;
import com.pyeongtaek.carbon.entity.bems.BemsStatDaily;
import com.pyeongtaek.carbon.entity.bems.BemsStatHourly;
import com.pyeongtaek.carbon.entity.bems.BemsStatMonthly;
import com.pyeongtaek.carbon.repository.bems.*;
import com.pyeongtaek.carbon.utils.PtscClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BemsService {

    private final BemsComplexRepository bemsComplexRepo;
    private final BemsStatHourlyRepository bemsStatHourlyRepo;
    private final BemsStatDailyRepository bemsStatDailyRepo;
    private final BemsStatMonthlyRepository bemsStatMonthlyRepo;
    private final PtscClient ptscClient; // electric_price는 PTSC 직접 호출 유지

    public PagedResult<ResComplex> getComplex(int pageNo, int pageSize) {
        var all = bemsComplexRepo.findAll();
        int total = all.size();
        int from = pageNo * pageSize;
        List<ResComplex> page = (from >= total) ? List.of() :
            all.subList(from, Math.min(from + pageSize, total)).stream()
               .map(e -> new ResComplex(e.getComplexCode(), e.getName(), e.getAddr(),
                                        str(e.getLat()), str(e.getLon()), str(e.getArea())))
               .toList();
        return new PagedResult<>(total, page);
    }

    public PagedResult<Map<String, Object>> getElectricPrice(String searchDate, int pageNo, int pageSize) {
        return ptscClient.getElectricPrice(searchDate, pageNo, pageSize);
    }

    public PagedResult<Map<String, Object>> getStat(String period, String type, String searchDate, int pageNo, int pageSize) {
        List<Map<String, Object>> all = switch (period) {
            case "ho" -> bemsStatHourlyRepo.findByValDateAndStatType(searchDate, type)
                    .stream().map(this::toMap).toList();
            case "da" -> bemsStatDailyRepo.findByValDateAndStatType(searchDate, type)
                    .stream().map(this::toMap).toList();
            case "mo" -> bemsStatMonthlyRepo.findByValDateAndStatType(searchDate, type)
                    .stream().map(this::toMap).toList();
            default -> List.of();
        };
        int total = all.size();
        int from = pageNo * pageSize;
        List<Map<String, Object>> page = (from >= total) ? List.of() :
                all.subList(from, Math.min(from + pageSize, total));
        return new PagedResult<>(total, page);
    }

    private Map<String, Object> toMap(BemsStatHourly e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("complex_code", e.getComplexCode());
        m.put("val_date", e.getValDate());
        m.put("stat_type", e.getStatType());
        m.put("val_0",  e.getVal0());  m.put("val_1",  e.getVal1());
        m.put("val_2",  e.getVal2());  m.put("val_3",  e.getVal3());
        m.put("val_4",  e.getVal4());  m.put("val_5",  e.getVal5());
        m.put("val_6",  e.getVal6());  m.put("val_7",  e.getVal7());
        m.put("val_8",  e.getVal8());  m.put("val_9",  e.getVal9());
        m.put("val_10", e.getVal10()); m.put("val_11", e.getVal11());
        m.put("val_12", e.getVal12()); m.put("val_13", e.getVal13());
        m.put("val_14", e.getVal14()); m.put("val_15", e.getVal15());
        m.put("val_16", e.getVal16()); m.put("val_17", e.getVal17());
        m.put("val_18", e.getVal18()); m.put("val_19", e.getVal19());
        m.put("val_20", e.getVal20()); m.put("val_21", e.getVal21());
        m.put("val_22", e.getVal22()); m.put("val_23", e.getVal23());
        return m;
    }

    private Map<String, Object> toMap(BemsStatDaily e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("complex_code", e.getComplexCode());
        m.put("val_date", e.getValDate());
        m.put("stat_type", e.getStatType());
        m.put("val", e.getVal());
        return m;
    }

    private Map<String, Object> toMap(BemsStatMonthly e) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("complex_code", e.getComplexCode());
        m.put("val_date", e.getValDate());
        m.put("stat_type", e.getStatType());
        m.put("val", e.getVal());
        return m;
    }

    private String str(Object o) {
        return o != null ? o.toString() : null;
    }
}
