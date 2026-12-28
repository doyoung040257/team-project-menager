package com.teamplan.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 팀원 목록 (api-spec 5.10). 현재 팀원만, 팀장 → 참여한 순서 */
@Getter
@AllArgsConstructor
public class MemberListResponse {

    private int memberCount;
    private int memberLimit;
    /** 접속 신호(W-09) 전이라 지금은 항상 false (development-plan 0장) */
    private boolean leaderAbsent;
    private List<MemberItem> members;
}
