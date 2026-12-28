package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 업무 상세의 팀 (api-spec 6.5 team: "← 팀 업무 목록", 팀 이름) */
@Getter
@AllArgsConstructor
public class TeamRef {

    private Long id;
    private String name;
}
