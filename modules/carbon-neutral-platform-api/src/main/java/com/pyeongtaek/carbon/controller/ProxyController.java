package com.pyeongtaek.carbon.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.Collections;

@RestController
public class ProxyController {

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${proxy.vworld.target:http://127.0.0.1:18090/req/wmts/1.0.0}")
    private String vworldTarget;

    @Value("${proxy.gcs.target:http://127.0.0.1:18090}")
    private String gcsTarget;

    /** VWorld WMTS 타일 프록시 — /vworld-wmts/** → api.vworld.kr/req/wmts/1.0.0/** */
    @RequestMapping("/vworld-wmts/**")
    public ResponseEntity<byte[]> proxyVworld(HttpMethod method, HttpServletRequest request) throws IOException {
        String path = extractSuffix(request, "/vworld-wmts");
        String query = request.getQueryString();
        String url = vworldTarget + path + (query != null ? "?" + query : "");
        return forward(method, request, url);
    }

    /** GCS/OLS 프록시 — /gcs/**, /ols/** → climate.gg.go.kr */
    @RequestMapping({"/gcs/**", "/ols/**"})
    public ResponseEntity<byte[]> proxyGcs(HttpMethod method, HttpServletRequest request) throws IOException {
        String uri = request.getRequestURI();
        String query = request.getQueryString();
        String url = gcsTarget + uri + (query != null ? "?" + query : "");
        return forward(method, request, url);
    }

    private String extractSuffix(HttpServletRequest request, String prefix) {
        String fullPath = (String) request.getAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE);
        return fullPath != null ? fullPath.substring(prefix.length()) : request.getRequestURI().substring(prefix.length());
    }

    private ResponseEntity<byte[]> forward(HttpMethod method, HttpServletRequest request, String targetUrl) throws IOException {
        HttpHeaders headers = new HttpHeaders();
        Collections.list(request.getHeaderNames()).stream()
                .filter(h -> !h.equalsIgnoreCase("host") && !h.equalsIgnoreCase("origin")
                        && !h.equalsIgnoreCase("referer"))
                .forEach(h -> headers.set(h, request.getHeader(h)));

        byte[] body = StreamUtils.copyToByteArray(request.getInputStream());
        HttpEntity<byte[]> entity = new HttpEntity<>(body.length > 0 ? body : null, headers);

        try {
            ResponseEntity<byte[]> resp = restTemplate.exchange(targetUrl, method, entity, byte[].class);
            HttpHeaders respHeaders = new HttpHeaders();
            resp.getHeaders().entrySet().stream()
                    .filter(e -> !e.getKey().equalsIgnoreCase("transfer-encoding"))
                    .forEach(e -> respHeaders.put(e.getKey(), e.getValue()));
            return ResponseEntity.status(resp.getStatusCode()).headers(respHeaders).body(resp.getBody());
        } catch (HttpStatusCodeException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsByteArray());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
        }
    }
}
