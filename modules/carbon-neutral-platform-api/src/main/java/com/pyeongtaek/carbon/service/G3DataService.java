package com.pyeongtaek.carbon.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.sql.Timestamp;
import java.util.*;

/** Card and monitoring share the same stored source data, never a live upstream request. */
@Service
@RequiredArgsConstructor
public class G3DataService {
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;
    @Value("${g3.allowed-models:CARBON_DEVICE_01}")
    private String allowedModels = "CARBON_DEVICE_01";
    @Value("${dashboard.data-health.inactive-threshold-hours:24}")
    private long inactiveHours = 24;

    public List<String> models() { return Arrays.stream(allowedModels.split(",")).map(String::trim).filter(s->!s.isEmpty()).toList(); }
    public record Snapshot(String id,String name,String modelId,Double lat,Double lon,
                           LocalDateTime receivedAt,String reportDate,JsonNode payload) {}

    @Transactional(readOnly=true)
    public List<Snapshot> snapshots(LocalDate from,LocalDate to) {
        String period = from == null ? "" : " AND measured_at >= :from AND measured_at < :until";
        var params=new HashMap<String,Object>(); params.put("models",models());
        if(from!=null) {params.put("from",from.atStartOfDay());params.put("until",to.plusDays(1).atStartOfDay());}
        if(models().isEmpty()) return List.of();
        var rows=jdbc.queryForList("""
            SELECT d.dvc_pk_id,d.dvc_nm,d.model_id,d.coordx,d.coordy,r.measured_at,r.payload::text AS payload
            FROM g3.g3_device d LEFT JOIN LATERAL (
              SELECT measured_at,payload FROM g3.g3_device_data
              WHERE dvc_pk_id=d.dvc_pk_id AND jsonb_typeof(payload)='object'
            """+period+" ORDER BY measured_at DESC,stream_nm LIMIT 1) r ON true WHERE d.model_id IN (:models) ORDER BY d.dvc_nm",params);
        return rows.stream().map(r->{
            JsonNode payload=json.createObjectNode();
            try {if(r.get("payload")!=null) payload=json.readTree(r.get("payload").toString());}
            catch(Exception e){throw new IllegalStateException("Invalid stored IoT payload",e);}
            LocalDateTime at=r.get("measured_at")==null?null:((Timestamp)r.get("measured_at")).toLocalDateTime();
            String report=payload.path("report_date").asText("");
            try {report=LocalDate.parse(report,DateTimeFormatter.BASIC_ISO_DATE).toString();}
            catch(Exception e){report=null;}
            return new Snapshot((String)r.get("dvc_pk_id"),(String)r.get("dvc_nm"),(String)r.get("model_id"),
                    number(r.get("coordy")),number(r.get("coordx")),at,report,payload);
        }).toList();
    }

    public Map<String,Object> latest(String id) {
        var s=snapshots(null,null).stream().filter(v->v.id().equals(id)).findFirst()
                .orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"IoT device not in configured scope"));
        var result=new LinkedHashMap<String,Object>();
        result.put("id",s.id()); result.put("name",s.name()); result.put("modelId",s.modelId());
        result.put("receivedAt",s.receivedAt()); result.put("reportDate",s.reportDate());
        result.put("hasData",s.receivedAt()!=null); result.put("values",s.payload());
        return result;
    }

    public List<DeviceHealthService.Device> health(LocalDate from,LocalDate to,LocalDateTime at) {
        boolean history=from!=null;
        return snapshots(from,to).stream().filter(s->!history || s.receivedAt()!=null).map(s->{
            boolean missing=s.receivedAt()==null || s.receivedAt().isBefore(at.minusHours(inactiveHours));
            String resultCode=s.payload().path("resultCode").asText("0");
            boolean error=!"0".equals(resultCode) && !"2000".equals(resultCode);
            String status=missing?"no-receive":error?"error":"normal";
            String reason=missing?"최근 "+inactiveHours+"시간 내 새 IoT 측정값이 없습니다.":error?"IoT 원천이 오류 결과를 보고했습니다.":"IoT 측정값 수신 정상";
            if(s.reportDate()!=null) reason+=" (자료 기준일 "+s.reportDate()+")";
            return new DeviceHealthService.Device("iot",s.id(),s.name(),"",s.receivedAt(),status,reason,s.lat(),s.lon());
        }).toList();
    }
    private Double number(Object v){return v instanceof Number n?n.doubleValue():null;}
}
