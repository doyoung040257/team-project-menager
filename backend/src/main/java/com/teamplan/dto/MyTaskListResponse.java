package com.teamplan.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 내 업무 (api-spec 6.1) */
@Getter
@AllArgsConstructor
public class MyTaskListResponse {

    private MyTaskSummary summary;
    /** 속한 팀이 있는지 (빈 화면 문구, ui-spec 6.5) */
    private boolean hasTeams;
    /** 완료 포함해 배정된 업무가 하나라도 있는지 */
    private boolean hasAssignedTasks;
    private List<MyTaskRow> tasks;
}
