package com.pyeongtaek.carbon.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.carbon.config.VWorldProperties;
import com.pyeongtaek.carbon.dto.SearchResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class VWorldSearchService {

    private final VWorldProperties props;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    /**
     * 장소/시설 + 주소 통합 검색
     */
    public List<SearchResult> search(String query) {
        List<SearchResult> results = new ArrayList<>();

        // 1. 장소/시설 검색 (type=place)
        try {
            results.addAll(searchByType(query, "SEARCH"));
        } catch (Exception e) {
            log.warn("VWorld SEARCH(place) 호출 실패: {}", e.getMessage());
        }

        // 2. 주소 검색 (type=address)
        try {
            results.addAll(searchByType(query, "COORDINATES"));
        } catch (Exception e) {
            log.warn("VWorld SEARCH(address) 호출 실패: {}", e.getMessage());
        }

        return results;
    }

    private List<SearchResult> searchByType(String query, String apiKey) throws Exception {
        VWorldProperties.ApiConfig api = props.getApi().get(apiKey);
        VWorldProperties.Params params = props.getParams();

        String url = UriComponentsBuilder
                .fromUriString(props.getDomain() + api.getUrl())
                .queryParam("service", api.getService())
                .queryParam("request", api.getRequest())
                .queryParam("type", api.getType())
                .queryParam("query", query)
                .queryParam("key", params.getKey())
                .queryParam("version", params.getVersion())
                .queryParam("crs", params.getCrs())
                .queryParam("size", params.getSize())
                .queryParam("page", params.getPage())
                .queryParam("format", params.getFormat())
                .queryParam("errorformat", params.getErrorformat())
                .build()
                .toUriString();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        JsonNode root = objectMapper.readTree(response.body());

        return parseResults(root, api.getType());
    }

    private List<SearchResult> parseResults(JsonNode root, String type) {
        List<SearchResult> results = new ArrayList<>();

        JsonNode response = root.path("response");
        String status = response.path("status").asText();

        if (!"OK".equalsIgnoreCase(status)) {
            return results;
        }

        JsonNode items = response.path("result").path("items");
        if (items.isMissingNode() || !items.isArray()) {
            return results;
        }

        for (JsonNode item : items) {
            try {
                JsonNode point = item.path("point");
                double lon = point.path("x").asDouble();
                double lat = point.path("y").asDouble();

                if (lon == 0 && lat == 0) continue;

                String address = item.path("address").isMissingNode()
                        ? item.path("roadAddress").asText("")
                        : item.path("address").asText("");

                results.add(SearchResult.builder()
                        .id(UUID.randomUUID().toString())
                        .name(item.path("title").asText(item.path("address").asText("")))
                        .address(address)
                        .category(item.path("category").asText(""))
                        .longitude(lon)
                        .latitude(lat)
                        .type("place".equals(type) ? "place" : "address")
                        .build());
            } catch (Exception e) {
                log.debug("결과 파싱 실패: {}", e.getMessage());
            }
        }

        return results;
    }
}
