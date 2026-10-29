package com.pyeongtaek.reward.config;

import com.pyeongtaek.reward.dto.auth.ReqLogin;
import com.pyeongtaek.reward.dto.common.ApiResponse;
import com.pyeongtaek.reward.dto.reward.ReqRewardData;
import com.pyeongtaek.reward.enums.ResultCode;
import com.pyeongtaek.reward.service.AuthService;
import com.pyeongtaek.reward.service.RewardService;
import com.pyeongtaek.reward.utils.RequestUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.stream.Collectors;

/**
 * G4 는 응답 본문의 resultCode 로 재전송 여부를 판단한다.
 * 검증 실패도 같은 형식으로 돌려주고, 상세 사유는 각 인터페이스의 이력 테이블에만 남긴다.
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class ApiExceptionHandler {

    private final RewardService rewardService;
    private final AuthService authService;

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException e,
                                                              HttpServletRequest request) {
        List<FieldError> errors = e.getBindingResult().getFieldErrors();
        ResultCode resultCode = resolve(errors);
        String detail = errors.stream()
                .map(f -> f.getField() + " " + f.getDefaultMessage())
                .collect(Collectors.joining(", "));
        String clientIp = RequestUtils.clientIp(request);

        log.warn("[Validation] 요청 검증 실패 resultCode={} : {}", resultCode.getCode(), detail);

        Object target = e.getBindingResult().getTarget();
        if (target instanceof ReqRewardData req) {
            rewardService.saveValidationFailLog(req, clientIp, resultCode, detail);
        } else if (target instanceof ReqLogin req) {
            authService.saveValidationFailLog(req, clientIp, resultCode, detail);
        }
        return ResponseEntity.ok(ApiResponse.fail(resultCode));
    }

    /** JSON 문법/구조 오류는 서버 장애와 구분하고 수신 본문을 기록한다. */
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadable(Exception e, HttpServletRequest request) {
        log.warn("[Validation] JSON 파싱 실패 - uri={}", request.getRequestURI());
        if ("/api/G6/rewardData".equals(request.getRequestURI())) {
            var cached = org.springframework.web.util.WebUtils.getNativeRequest(request,
                    org.springframework.web.util.ContentCachingRequestWrapper.class);
            String body = cached == null ? "(본문 읽기 실패)"
                    : new String(cached.getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            try {
                rewardService.saveRawFailLog(body, RequestUtils.clientIp(request), ResultCode.TYPE_MISMATCH,
                        "JSON 파싱 실패 (본문은 최대 64KiB까지 기록)");
            } catch (Exception logError) {
                log.error("[Validation] 파싱 실패 이력 저장 실패", logError);
            }
        }
        return ResponseEntity.ok(ApiResponse.fail(ResultCode.TYPE_MISMATCH));
    }

    /**
     * 처리되지 않은 예외. 이 핸들러가 없으면 500 이 나면서 /error 로 포워딩되고,
     * /error 는 인증이 필요한 경로라 서버 오류가 "인증 실패(4)" 로 둔갑한다.
     * G4 의 재전송 판단이 뒤집히므로 반드시 9 로 응답한다.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception e, HttpServletRequest request) {
        log.error("[Error] 처리되지 않은 예외 - uri={}, ip={}",
                request.getRequestURI(), RequestUtils.clientIp(request), e);
        return ResponseEntity.ok(ApiResponse.fail(ResultCode.SERVER_ERROR));
    }

    /** 필수값 누락과 길이 초과가 함께 발생하면 더 근본적인 필수값 누락을 우선한다. */
    private ResultCode resolve(List<FieldError> errors) {
        boolean missing = errors.stream().anyMatch(f -> "NotBlank".equals(f.getCode()));
        return missing ? ResultCode.REQUIRED_MISSING : ResultCode.LENGTH_EXCEEDED;
    }
}
