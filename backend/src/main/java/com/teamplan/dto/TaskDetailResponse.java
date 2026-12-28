package com.teamplan.dto;

import com.teamplan.entity.TaskStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 업무 상세 (api-spec 6.5). 내용 수정(6.8) 성공 응답에도 씁니다 */
@Getter
@AllArgsConstructor
public class TaskDetailResponse {

    private Long id;
    private String title;
    private String description;
    private TaskStatus status;
    private LocalDate dueDate;
    private DeadlineBadge badge;
    /** 미배정이면 null */
    private Person assignee;
    private Instant createdAt;
    private TeamRef team;
    private Person creator;
    /** 유효한 잠금이 없으면 null */
    private LockInfo lock;
    private TaskPermissions permissions;
    /** canAssign일 때 현재 팀원, 아니면 [] */
    private List<MemberOption> assigneeOptions;
    /** 댓글은 W-16에서 붙입니다. 지금은 항상 [] */
    private List<Object> comments;
    private List<HistoryItem> histories;
}
