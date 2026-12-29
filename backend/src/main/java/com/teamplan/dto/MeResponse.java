package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 내 정보 Me 객체 (api-spec 4.4). 전체 이메일은 본인에게만 보냅니다(P-8) */
@Getter
@AllArgsConstructor
public class MeResponse {

    private Long id;
    private String email;
    private String name;
}
