package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 가린 이메일을 항상 붙이는 사람 (api-spec 2.2). 담당자 선택 목록에 씁니다 */
@Getter
@AllArgsConstructor
public class MemberOption {

    private Long userId;
    private String name;
    private String maskedEmail;
}
