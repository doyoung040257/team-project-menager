package com.teamplan.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 팀 업무 목록 (api-spec 6.3) */
@Getter
@AllArgsConstructor
public class TaskListResponse {

    private List<TaskRow> tasks;
    private List<FilterMember> filterMembers;
}
