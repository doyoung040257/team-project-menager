package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 칸별 오류 (api-spec 1.5 fieldErrors[]) */
@Getter
@AllArgsConstructor
public class FieldErrorItem {

    private String field;
    private String message;
}
