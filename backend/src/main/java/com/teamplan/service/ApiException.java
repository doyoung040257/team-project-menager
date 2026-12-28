package com.teamplan.service;

import com.teamplan.dto.FieldErrorItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Getter;

/**
 * Service가 던지는 실패. GlobalExceptionHandler가 api-spec 1.5 공통 형식으로 바꿉니다.
 * 예) new ApiException(ErrorCode.NOT_FOUND)
 *     new ApiException(ErrorCode.VALIDATION, fieldErrors)
 *     new ApiException(ErrorCode.LIMIT_EXCEEDED, "팀의 업무는 최대 500개까지 등록할 수 있습니다", details)
 */
@Getter
public class ApiException extends RuntimeException {

    private final ErrorCode errorCode;
    private final List<FieldErrorItem> fieldErrors;
    private final Map<String, Object> details;

    public ApiException(ErrorCode errorCode) {
        this(errorCode, errorCode.getDefaultMessage(), new ArrayList<>(), null);
    }

    public ApiException(ErrorCode errorCode, List<FieldErrorItem> fieldErrors) {
        this(errorCode, errorCode.getDefaultMessage(), fieldErrors, null);
    }

    public ApiException(ErrorCode errorCode, String message, Map<String, Object> details) {
        this(errorCode, message, new ArrayList<>(), details);
    }

    public ApiException(ErrorCode errorCode, String message, List<FieldErrorItem> fieldErrors,
                        Map<String, Object> details) {
        super(message);
        this.errorCode = errorCode;
        this.fieldErrors = fieldErrors;
        this.details = details;
    }
}
