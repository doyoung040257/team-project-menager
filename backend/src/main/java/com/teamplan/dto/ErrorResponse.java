package com.teamplan.dto;

import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 모든 오류의 공통 형식 (api-spec 1.5) */
@Getter
@AllArgsConstructor
public class ErrorResponse {

    private String code;
    private String message;
    /** 없으면 [] */
    private List<FieldErrorItem> fieldErrors;
    /** 없으면 null */
    private Map<String, Object> details;
}
