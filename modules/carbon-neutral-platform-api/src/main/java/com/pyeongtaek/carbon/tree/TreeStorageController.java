package com.pyeongtaek.carbon.tree;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** Read-only storage data, separate from the absorption import and operational DB. */
@RestController
@RequestMapping("/api/carbon/tree-storage")
public class TreeStorageController {
    private final ObjectMapper mapper;
    private final String base;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private JsonNode boundaryCache;
    private JsonNode cached;
    private long expires;
    public TreeStorageController(ObjectMapper mapper,
            @Value("${app.tree-refresh.source-base-url:http://127.0.0.1:18090/ips}") String base) {
        this.mapper = mapper; this.base = base.replaceAll("/+$", "");
    }
    @GetMapping("/boundaries")
    public synchronized JsonNode boundaries() {
        try {
            if (boundaryCache == null) {
                var value = read("/data/chart/bjd/20250610/emd-4122.json");
                if (value.path("features").size() != 37) throw new IllegalStateException("Incomplete boundaries");
                boundaryCache = value;
            }
            return boundaryCache.deepCopy();
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Legal district boundaries unavailable", e);
        }
    }
    @GetMapping
    public synchronized JsonNode get() {
        if (cached != null && System.currentTimeMillis() < expires) return cached.deepCopy();
        var executor = Executors.newFixedThreadPool(6);
        try {
            JsonNode boundaries = boundaries();
            if (boundaries.path("features").size() != 37) throw new IllegalStateException("Incomplete boundaries");
            List<Callable<JsonNode>> jobs = new ArrayList<>();
            Set<String> codes = new HashSet<>();
            for (JsonNode f : boundaries.path("features")) {
                String code = f.path("properties").path("cd").asText();
                if (!code.matches("41220[0-9]{3}") || !codes.add(code)) throw new IllegalStateException("Invalid district");
                jobs.add(() -> {
                    JsonNode rows = read("/carbon/tree-storage/stdg?admdstSeCd=ADM004&admdstCd=" + code + "&stdgCd=" + code);
                    if (!rows.isArray() || rows.isEmpty()) throw new IllegalStateException("Missing district storage");
                    for (JsonNode r : rows) {
                        if (!code.equals(r.path("stdgCd").asText().trim()) || !r.has("cbnStrgat") || !r.has("biotopArea"))
                            throw new IllegalStateException("Invalid storage schema");
                    }
                    return rows;
                });
            }
            var all = mapper.createArrayNode();
            for (Future<JsonNode> result : executor.invokeAll(jobs, 40, TimeUnit.SECONDS)) {
                for (JsonNode row : result.get()) all.add(row);
            }
            var response = mapper.createObjectNode();
            response.set("boundaries", boundaries);
            response.set("rows", all);
            cached = response; expires = System.currentTimeMillis() + 3600000;
            return response.deepCopy();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Tree storage interrupted", e);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Tree storage source unavailable or incomplete", e);
        } finally { executor.shutdownNow(); }
    }
    private JsonNode read(String path) throws Exception {
        var result = client.send(HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(12)).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (result.statusCode() != 200) throw new IllegalStateException("Source HTTP " + result.statusCode());
        return mapper.readTree(result.body());
    }
}
