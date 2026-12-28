package com.teamplan.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 주의할 업무 세 묶음 (api-spec 6.2 attention). 한 업무가 두 묶음에 들어갈 수 있음 */
@Getter
@AllArgsConstructor
public class DashboardAttention {

    /** 완료되지 않은 미배정 업무 (U-1) */
    private List<TaskRow> unassigned;
    private List<TaskRow> overdue;
    private List<TaskRow> imminent;
}
