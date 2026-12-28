package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 팀원별 현황 한 줄 (api-spec 6.2 memberStats[], U-5) */
@Getter
@AllArgsConstructor
public class MemberStat {

    private Person member;
    /** 담당한 모든 업무(완료 포함) */
    private int assigned;
    private int done;
    /** DOING 수 */
    private int inProgress;
    private int overdue;
}
