package com.pyeongtaek.carbon.controller;

import com.pyeongtaek.carbon.dto.auth.ReqLogin;
import com.pyeongtaek.carbon.dto.auth.ReqRefreshToken;
import com.pyeongtaek.carbon.dto.auth.ResTokens;
import com.pyeongtaek.carbon.dto.auth.ResUserInfo;
import com.pyeongtaek.carbon.dto.common.ApiResponse;
import com.pyeongtaek.carbon.service.ApiLogService;
import com.pyeongtaek.carbon.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Tag(name = "Auth", description = "인증 API")
@RestController
@RequestMapping("/api/auth/v1")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final ApiLogService apiLogService;

    @Operation(summary = "로그인", description = "user_id/user_pw로 access_token, refresh_token 발급")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "로그인 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "인증 실패")
    })
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<ResTokens>> login(@Valid @RequestBody ReqLogin req) {
        return ResponseEntity.ok(ApiResponse.success(authService.login(req)));
    }

    @Operation(summary = "로그아웃")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(@AuthenticationPrincipal String userId) {
        authService.logout(userId);
        return ResponseEntity.ok(ApiResponse.success());
    }

    @Operation(summary = "토큰 갱신", description = "refresh_token으로 새 access_token 발급")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<ResTokens>> refresh(@Valid @RequestBody ReqRefreshToken req) {
        return ResponseEntity.ok(ApiResponse.success(authService.refresh(req)));
    }

    @Operation(summary = "내 정보 조회")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<ResUserInfo>> me(@AuthenticationPrincipal String userId) {
        return ResponseEntity.ok(ApiResponse.success(authService.getMe(userId)));
    }

    @Operation(summary = "API 로그 조회/수집",
            description = "date 파라미터 없으면 외부 API 전체 호출 후 저장, 있으면 해당 날짜 로그 조회 (yyyyMMdd)")
    @GetMapping("/log")
    public ResponseEntity<ApiResponse<Map<String, String>>> log(
            @RequestParam(required = false) String date) {
        Map<String, String> results = date != null
                ? apiLogService.readLoggedApis(date)
                : apiLogService.logAllApis();
        return ResponseEntity.ok(ApiResponse.success(results));
    }
}
