package com.pyeongtaek.reward.controller;

import com.pyeongtaek.reward.dto.auth.ReqLogin;
import com.pyeongtaek.reward.dto.auth.ResTokens;
import com.pyeongtaek.reward.dto.common.ApiResponse;
import com.pyeongtaek.reward.service.AuthService;
import com.pyeongtaek.reward.utils.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Auth", description = "G4 연계 인증 API")
@RestController
@RequestMapping("/api/G6/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "엑세스 토큰 발급",
            description = "IF-G6CP-G4-R001. 고정 계정으로 로그인해 access_token 을 발급받는다.")
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<ResTokens>> login(@Valid @RequestBody ReqLogin req,
                                                        HttpServletRequest request) {
        return ResponseEntity.ok(authService.login(req, RequestUtils.clientIp(request)));
    }
}
