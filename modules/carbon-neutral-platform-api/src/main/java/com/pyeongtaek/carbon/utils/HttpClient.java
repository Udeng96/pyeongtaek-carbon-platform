package com.pyeongtaek.carbon.utils;

import com.pyeongtaek.carbon.dto.common.PagedResult;
import com.pyeongtaek.carbon.service.ApiCallAuditService;
import com.pyeongtaek.carbon.service.ApiCallAuditService.Call;
import com.pyeongtaek.carbon.service.ApiCallAuditService.ProviderResultException;
import com.pyeongtaek.carbon.dto.ptsc.PtscPagedResult;
import com.pyeongtaek.carbon.dto.ptsc.PtscResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import java.time.Duration;

import java.util.function.Supplier;

@Slf4j
@Component
public class HttpClient {

    private final RestClient restClient;
    private final ApiCallAuditService audit;

    @org.springframework.beans.factory.annotation.Autowired
    public HttpClient(RestClient.Builder builder, ApiCallAuditService audit) {
        this(builder, Duration.ofSeconds(10), Duration.ofSeconds(30), audit);
    }

    HttpClient(RestClient.Builder builder, Duration connectTimeout, Duration readTimeout, ApiCallAuditService audit) {
        this.audit = audit;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.restClient = builder.requestFactory(factory).build();
    }

    /**
     * 401 시 tokenInvalidator 실행 후 1회 재시도
     */
    public <T> PagedResult<T> doGet(
            String url,
            Supplier<String> tokenSupplier,
            Runnable tokenInvalidator,
            ParameterizedTypeReference<PtscResponse<PtscPagedResult<T>>> typeRef,
            Object... vars) {
        return doGet(url, tokenSupplier, tokenInvalidator, typeRef, true, vars);
    }

    private <T> PagedResult<T> doGet(
            String url,
            Supplier<String> tokenSupplier,
            Runnable tokenInvalidator,
            ParameterizedTypeReference<PtscResponse<PtscPagedResult<T>>> typeRef,
            boolean retry,
            Object... vars) {
        try {
            var call = hourlyCall(url, retry ? 1 : 2, vars);
            Supplier<org.springframework.http.ResponseEntity<PtscResponse<PtscPagedResult<T>>>> request = () ->
                    restClient.get().uri(url, vars)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenSupplier.get())
                            .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                            .retrieve().toEntity(typeRef);
            PtscResponse<PtscPagedResult<T>> response;
            if (call != null) {
                response = audit.fetch(call, request, body -> {
                    validatePage(body);
                    if (body.getResult().getList() == null)
                        throw new IllegalStateException("Provider response is missing list");
                    return body.getResult().getList().size();
                });
            } else {
                response = request.get().getBody();
                validatePage(response);
            }
            return response.getResult().toPagedResult();
        } catch (ProviderResultException e) {
            // HTTP 200 may still report expired credentials. Log N before retrying.
            if ("401".equals(e.code()) && retry) {
                tokenInvalidator.run();
                return doGet(url, tokenSupplier, tokenInvalidator, typeRef, false, vars);
            }
            throw e;
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.UNAUTHORIZED && retry) {
                log.warn("Token expired, re-logging in");
                tokenInvalidator.run();
                return doGet(url, tokenSupplier, tokenInvalidator, typeRef, false, vars);
            }
            throw e;
        }
    }

    private <T> void validatePage(PtscResponse<PtscPagedResult<T>> body) {
        if (body != null && body.getResultCode() != null && !"200".equals(body.getResultCode()))
            throw new ProviderResultException(body.getResultCode());
        if (body == null || body.getResult() == null)
            throw new IllegalStateException("Provider response is missing result");
    }

    private Call hourlyCall(String template, int attempt, Object... vars) {
        var uri = org.springframework.web.util.UriComponentsBuilder.fromUriString(template)
                .buildAndExpand(vars);
        String path = uri.getPath();
        String job, table;
        if (path != null && path.startsWith("/api/bems/v1/stat/ho/")) {
            job = "BEMS_HO"; table = "g1.bems_stat_hourly";
        } else if (path != null && path.startsWith("/api/krems/v1/stat/ho/")) {
            job = "KREMS_HO"; table = "g1.krems_stat_hourly";
        } else return null;
        var params = new java.util.LinkedHashMap<String, Object>();
        for (String key : java.util.List.of("searchDate", "pageNo", "pageSize")) {
            if (uri.getQueryParams().containsKey(key)) params.put(key, uri.getQueryParams().getFirst(key));
        }
        var safeUrl = org.springframework.web.util.UriComponentsBuilder.fromUriString(uri.toUriString())
                .userInfo(null).replaceQuery(null).fragment(null).build().toUriString();
        return new Call(job, table, safeUrl, params, attempt);
    }

    public <T> T doPost(String url, Object body, ParameterizedTypeReference<T> typeRef) {
        return restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .body(body)
                .retrieve()
                .body(typeRef);
    }
}
