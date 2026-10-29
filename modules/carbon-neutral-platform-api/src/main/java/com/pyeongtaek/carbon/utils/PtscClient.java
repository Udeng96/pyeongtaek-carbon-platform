package com.pyeongtaek.carbon.utils;

import com.pyeongtaek.carbon.dto.bems.ResComplex;
import com.pyeongtaek.carbon.dto.common.PagedResult;
import com.pyeongtaek.carbon.dto.krems.ResPlant;
import com.pyeongtaek.carbon.dto.ptsc.PtscLoginResult;
import com.pyeongtaek.carbon.dto.ptsc.PtscPagedResult;
import com.pyeongtaek.carbon.dto.ptsc.PtscResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
public class PtscClient {

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String userId;
    private final String userPw;
    private volatile String accessToken;

    public PtscClient(
            HttpClient httpClient,
            @Value("${ptsc.base-url}") String baseUrl,
            @Value("${app.log.user-id}") String userId,
            @Value("${app.log.user-pw}") String userPw) {
        this.httpClient = httpClient;
        this.baseUrl = baseUrl;
        this.userId = userId;
        this.userPw = userPw;
    }

    private synchronized void login() {
        Map<String, String> body = Map.of("user_id", userId, "user_pw", userPw);
        PtscResponse<PtscLoginResult> response = httpClient.doPost(
                baseUrl + "/api/auth/v1/login",
                body,
                new ParameterizedTypeReference<PtscResponse<PtscLoginResult>>() {});
        if (response != null && response.getResult() != null) {
            this.accessToken = response.getResult().getAccessToken();
        }
    }

    private String getToken() {
        if (accessToken == null) {
            login();
        }
        return accessToken;
    }

    // ── BEMS ──────────────────────────────────────────────────────────────────

    public PagedResult<ResComplex> getComplex(int pageNo, int pageSize) {
        return httpClient.doGet(
                baseUrl + "/api/bems/v1/complex?pageNo={p}&pageSize={s}",
                this::getToken,
                () -> accessToken = null,
                new ParameterizedTypeReference<PtscResponse<PtscPagedResult<ResComplex>>>() {},
                pageNo, pageSize);
    }

    public PagedResult<Map<String, Object>> getElectricPrice(String searchDate, int pageNo, int pageSize) {
        return httpClient.doGet(
                baseUrl + "/api/bems/v1/electric_price?searchDate={d}&pageNo={p}&pageSize={s}",
                this::getToken,
                () -> accessToken = null,
                new ParameterizedTypeReference<PtscResponse<PtscPagedResult<Map<String, Object>>>>() {},
                searchDate, pageNo, pageSize);
    }

    public PagedResult<Map<String, Object>> getBemsStats(String period, String type, String searchDate, int pageNo, int pageSize) {
        return httpClient.doGet(
                baseUrl + "/api/bems/v1/stat/{period}/{type}?searchDate={d}&pageNo={p}&pageSize={s}",
                this::getToken,
                () -> accessToken = null,
                new ParameterizedTypeReference<PtscResponse<PtscPagedResult<Map<String, Object>>>>() {},
                period, type, searchDate, pageNo, pageSize);
    }

    // ── KREMS ─────────────────────────────────────────────────────────────────

    public PagedResult<ResPlant> getPlants(int pageNo, int pageSize) {
        return httpClient.doGet(
                baseUrl + "/api/krems/v1/plants?pageNo={p}&pageSize={s}",
                this::getToken,
                () -> accessToken = null,
                new ParameterizedTypeReference<PtscResponse<PtscPagedResult<ResPlant>>>() {},
                pageNo, pageSize);
    }

    public PagedResult<Map<String, Object>> getKremsStats(String period, String type, String searchDate, int pageNo, int pageSize) {
        return httpClient.doGet(
                baseUrl + "/api/krems/v1/stat/{period}/{type}?searchDate={d}&pageNo={p}&pageSize={s}",
                this::getToken,
                () -> accessToken = null,
                new ParameterizedTypeReference<PtscResponse<PtscPagedResult<Map<String, Object>>>>() {},
                period, type, searchDate, pageNo, pageSize);
    }
}
