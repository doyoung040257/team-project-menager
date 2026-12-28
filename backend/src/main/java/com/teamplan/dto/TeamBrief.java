package com.teamplan.dto;

import com.teamplan.entity.TeamColor;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 내 업무 행의 팀 이름·색 점 (api-spec 6.1 tasks[].team) */
@Getter
@AllArgsConstructor
public class TeamBrief {

    private Long id;
    private String name;
    private TeamColor color;
}
