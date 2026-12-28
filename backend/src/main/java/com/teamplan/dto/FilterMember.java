package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 담당자 필터의 "현재 팀원별" 선택지 (api-spec 6.3) */
@Getter
@AllArgsConstructor
public class FilterMember {

    private Long userId;
    private String displayName;
}
