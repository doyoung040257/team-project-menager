package com.teamplan.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 팀 대시보드 (api-spec 6.2) */
@Getter
@AllArgsConstructor
public class DashboardResponse {

    private DashboardCounts counts;
    private DashboardAttention attention;
    /** 현재 팀원만(S-16). 순서는 팀원 목록(5.10)과 같음 */
    private List<MemberStat> memberStats;
    /** 팀장이면 미배정 행에 "담당자 지정" */
    private boolean canAssign;
}
