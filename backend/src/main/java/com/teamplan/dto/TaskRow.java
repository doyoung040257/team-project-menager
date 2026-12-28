package com.teamplan.dto;

import com.teamplan.entity.TaskStatus;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 업무 목록 한 줄 (api-spec 2.4). 업무 등록 성공 응답(6.4)에도 씁니다 */
@Getter
@AllArgsConstructor
public class TaskRow {

    private Long id;
    private String title;
    private TaskStatus status;
    private LocalDate dueDate;
    /** 완료 업무, 마감이 3일 이상 남은 업무는 null */
    private DeadlineBadge badge;
    /** 미배정이면 null */
    private Person assignee;
    private Instant createdAt;
    /** 담당자이거나 팀장. 미배정이면 팀장만 (P-4) */
    private boolean canChangeStatus;
}
