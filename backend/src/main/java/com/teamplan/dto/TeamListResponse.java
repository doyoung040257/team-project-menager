package com.teamplan.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 내 팀 목록 (api-spec 5.1) */
@Getter
@AllArgsConstructor
public class TeamListResponse {

    private List<TeamListItem> teams;
}
