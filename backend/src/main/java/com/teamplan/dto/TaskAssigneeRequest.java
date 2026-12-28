package com.teamplan.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 담당자 배정·변경·해제 요청 (api-spec 6.10).
 * assigneeId는 null이어도 되지만 키는 있어야 합니다. 키가 왔는지 기억하려고 setter만 직접 씁니다.
 */
@Getter
@NoArgsConstructor
public class TaskAssigneeRequest {

    /** null이면 담당자 해제(P-3) */
    private Long assigneeId;

    /** 요청 JSON에 assigneeId 키가 있었는지 */
    private boolean assigneeIdPresent;

    public void setAssigneeId(Long assigneeId) {
        this.assigneeId = assigneeId;
        this.assigneeIdPresent = true;
    }
}
