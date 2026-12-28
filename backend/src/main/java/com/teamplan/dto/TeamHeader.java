package com.teamplan.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.teamplan.entity.TeamColor;
import com.teamplan.entity.TeamRole;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 팀 머리 (api-spec 5.3) */
@Getter
@AllArgsConstructor
public class TeamHeader {

    private Long id;
    private String name;
    private String description;
    private TeamColor color;
    private TeamRole myRole;

    /** Lombok getter는 isLeader()이고, JSON 이름은 명세대로 "isLeader"로 지정합니다 */
    @JsonProperty("isLeader")
    private boolean leader;
}
