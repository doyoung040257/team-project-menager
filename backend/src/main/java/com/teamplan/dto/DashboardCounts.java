package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 대시보드 숫자 카드 (api-spec 6.2 counts, G-2) */
@Getter
@AllArgsConstructor
public class DashboardCounts {

    /** 전체 업무(떠난 팀원의 완료 포함) */
    private int total;
    private int done;
    /** 완료되지 않은 업무 중 지연 */
    private int overdue;
    /** 완료되지 않은 업무 중 임박 */
    private int imminent;
}
