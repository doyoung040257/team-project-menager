package com.teamplan.controller;

import com.teamplan.dto.ErrorResponse;
import com.teamplan.dto.FieldErrorItem;
import com.teamplan.service.ApiException;
import com.teamplan.service.ErrorCode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** 모든 실패를 api-spec 1.5 공통 형식으로 보냅니다 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Service가 던진 실패 (404, 403, 400, 409) */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException e) {
        return toResponse(e.getErrorCode(), e.getMessage(), e.getFieldErrors(), e.getDetails());
    }

    /** @Valid 검사 실패 → 칸마다 첫 번째 오류만 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleNotValid(MethodArgumentNotValidException e) {
        List<FieldErrorItem> fieldErrors = new ArrayList<>();
        Set<String> seenFields = new HashSet<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            if (seenFields.add(error.getField())) {
                fieldErrors.add(new FieldErrorItem(error.getField(), error.getDefaultMessage()));
            }
        }
        return toResponse(ErrorCode.VALIDATION, ErrorCode.VALIDATION.getDefaultMessage(), fieldErrors, null);
    }

    /** 본문이 JSON이 아니거나 날짜 형식이 틀림 */
    @ExceptionHandler({HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class})
    public ResponseEntity<ErrorResponse> handleUnreadable(Exception e) {
        return toResponse(ErrorCode.VALIDATION, ErrorCode.VALIDATION.getDefaultMessage(), new ArrayList<>(), null);
    }

    /** 주소의 id가 숫자가 아니면 없는 대상(404), 쿼리 값(예: includeDone=abc)이 틀리면 입력 오류(400) */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        if (e.getParameter().hasParameterAnnotation(PathVariable.class)) {
            return toResponse(ErrorCode.NOT_FOUND, ErrorCode.NOT_FOUND.getDefaultMessage(), new ArrayList<>(), null);
        }
        return toResponse(ErrorCode.VALIDATION, ErrorCode.VALIDATION.getDefaultMessage(), new ArrayList<>(), null);
    }

    /** 없는 주소, 지원하지 않는 메서드는 없는 대상으로 봅니다 */
    @ExceptionHandler({NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class})
    public ResponseEntity<ErrorResponse> handleNotFound(Exception e) {
        return toResponse(ErrorCode.NOT_FOUND, ErrorCode.NOT_FOUND.getDefaultMessage(), new ArrayList<>(), null);
    }

    /** 토큰이 없거나 만료·위조됨, 탈퇴한 계정 (SecurityConfig의 인증 실패 처리기가 넘김). 토큰 내용은 남기지 않습니다 */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleUnauthenticated(AuthenticationException e) {
        return toResponse(ErrorCode.UNAUTHENTICATED, ErrorCode.UNAUTHENTICATED.getDefaultMessage(), new ArrayList<>(),
                null);
    }

    /** 접근 거부 (SecurityConfig의 접근 거부 처리기가 넘김) */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException e) {
        return toResponse(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.getDefaultMessage(), new ArrayList<>(), null);
    }

    /** 그 밖의 서버 오류 (E-04). 요청 내용은 로그에 남기지 않습니다 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        log.error("처리하지 못한 오류: {}", e.getClass().getName());
        return toResponse(ErrorCode.PROCESS_FAILED, ErrorCode.PROCESS_FAILED.getDefaultMessage(),
                new ArrayList<>(), null);
    }

    private ResponseEntity<ErrorResponse> toResponse(ErrorCode code, String message, List<FieldErrorItem> fieldErrors,
                                                     Map<String, Object> details) {
        ErrorResponse body = new ErrorResponse(code.name(), message, fieldErrors, details);
        return ResponseEntity.status(code.getStatus()).body(body);
    }
}
