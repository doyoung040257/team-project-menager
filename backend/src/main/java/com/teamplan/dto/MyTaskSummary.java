package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** 내 업무 위쪽 요약 (api-spec 6.1 summary, U-30). 완료한 업무 보기와 관계없음 */
@Getter
@AllArgsConstructor
public class MyTaskSummary {

    /** 완료하지 않은 내 업무 수 */
    private int remaining;
    private int overdue;
    private int imminent;
}
