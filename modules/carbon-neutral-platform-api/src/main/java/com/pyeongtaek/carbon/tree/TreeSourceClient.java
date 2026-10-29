package com.pyeongtaek.carbon.tree;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.math.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** The same district API used by the Gyeonggi climate portal's tree table. */
@Component
public class TreeSourceClient {
    private final String base;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    public TreeSourceClient(ObjectMapper mapper,
            @Value("${app.tree-refresh.source-base-url:http://127.0.0.1:18090/ips}") String base) {
        this.mapper = mapper;
        URI uri=URI.create(base);
        require(Set.of("http","https").contains(uri.getScheme()) && uri.getHost()!=null
                && uri.getQuery()==null && uri.getFragment()==null && uri.getUserInfo()==null,"Invalid configured tree source URL");
        this.base=base.replaceAll("/+$", "");
    }

    public record Row(int year, String code, String name, String category, String categoryName,
                      BigDecimal gppPerArea, BigDecimal nppPerArea, BigDecimal gpp,
                      BigDecimal npp, BigDecimal area) {}
    public record Snapshot(int year, int districtCount, int detailCount, String digest,
                           BigDecimal totalNpp, List<Row> rows) {}

    public Snapshot fetch() {
        var executor = Executors.newFixedThreadPool(4);
        try {
            JsonNode all = get("/area/emd");
            require(all.isArray(), "District response is not an array");
            Map<String,String> areas = new TreeMap<>();
            for (JsonNode a : all) {
                String code = a.path("emdCd").asText().trim();
                if (code.startsWith("41220")) {
                    String name = a.path("emdKorNm").asText().trim();
                    require(code.matches("41220[0-9]{3}") && !name.isBlank(), "Invalid district");
                    require(areas.put(code, name) == null, "Duplicate district");
                }
            }
            // Fail closed if administrative coverage changes; review the new scope before import.
            require(areas.size() == 37 && new HashSet<>(areas.values()).size() == 37,
                    "Expected 37 distinct Pyeongtaek districts");
            List<Callable<List<Row>>> jobs = new ArrayList<>();
            areas.forEach((code,name) -> jobs.add(() -> parseDistrict(get(
                "/carbon/absorption/stdg?admdstSeCd=ADM004&admdstCd=" + code + "&stdgCd=" + code
                + "&admdstNm=" + URLEncoder.encode(name, StandardCharsets.UTF_8)), code, name)));
            List<Row> rows = new ArrayList<>();
            for (Future<List<Row>> f : executor.invokeAll(jobs, 120, TimeUnit.SECONDS)) rows.addAll(f.get());
            return snapshot(rows, areas.size());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Tree source request interrupted");
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Tree source incomplete or invalid; no data was written", e);
        } finally { executor.shutdownNow(); }
    }

    private JsonNode get(String path) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json").GET().build();
        var result = http.send(request, HttpResponse.BodyHandlers.ofString());
        require(result.statusCode() == 200, "Source HTTP failure");
        return mapper.readTree(result.body());
    }

    static List<Row> parseDistrict(JsonNode data, String code, String name) {
        require(data.isArray() && !data.isEmpty(), "Empty district data");
        List<Row> rows = new ArrayList<>();
        for (JsonNode n : data) {
            int year = Integer.parseInt(n.path("fbctnYr").asText());
            String category = n.path("lclsfCd").asText().trim();
            String categoryName = n.path("lclsfNm").asText().trim();
            require(year >= 2000 && year <= 2100 && category.matches("[A-I]") && !categoryName.isBlank(), "Invalid year/category");
            require(code.equals(n.path("stdgCd").asText().trim())
                    && name.equals(n.path("stdgNm").asText().trim()), "District mismatch");
            rows.add(new Row(year, code, name, category, categoryName,
                    number(n,"sqmt1Gpp",9,false), number(n,"sqmt1Npp",9,false),
                    number(n,"biotopWholGpp",4,false), number(n,"biotopWholNpp",4,true),
                    number(n,"biotopArea",5,true)));
        }
        return rows;
    }

    static Snapshot snapshot(List<Row> input, int districts) throws Exception {
        List<Row> rows = input.stream().sorted(Comparator.comparing(Row::code).thenComparing(Row::category)).toList();
        require(!rows.isEmpty(), "Empty snapshot");
        int year = rows.get(0).year();
        Set<String> keys = new HashSet<>();
        for (Row r : rows) require(r.year() == year && keys.add(r.code()+":"+r.category()), "Mixed years or duplicate keys");
        require(rows.stream().map(Row::code).distinct().count() == districts, "Incomplete districts");
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(rows.toString().getBytes(StandardCharsets.UTF_8)));
        return new Snapshot(year,districts,rows.size(),digest,
                rows.stream().map(Row::npp).reduce(BigDecimal.ZERO,BigDecimal::add),rows);
    }

    private static BigDecimal number(JsonNode row, String field, int scale, boolean required) {
        require(row.has(field), "Missing source field " + field);
        if (row.get(field).isNull()) { require(!required, "Missing required value " + field); return null; }
        BigDecimal value = new BigDecimal(row.get(field).asText()).setScale(scale, RoundingMode.HALF_UP);
        require(value.signum() >= 0 && value.precision() <= 18, "Invalid numeric value " + field);
        return value;
    }
    private static void require(boolean valid, String message) { if (!valid) throw new IllegalArgumentException(message); }
}
