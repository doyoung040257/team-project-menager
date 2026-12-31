package com.teamplan.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.teamplan.entity.TeamColor;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 내 팀 목록의 팀 한 줄 (api-spec 5.1 teams[]) */
@Getter
@AllArgsConstructor
public class TeamListItem {

    private Long id;
    private String name;
    private TeamColor color;

    /** Lombok getter는 isLeader()이고, JSON 이름은 명세대로 "isLeader"로 지정합니다 */
    @JsonProperty("isLeader")
    private boolean leader;
}
