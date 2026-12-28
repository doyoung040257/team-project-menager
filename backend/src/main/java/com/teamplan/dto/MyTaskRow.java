package com.teamplan.dto;

import com.teamplan.entity.TaskStatus;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** 내 업무 한 줄 (api-spec 6.1): TaskRow에서 assignee를 빼고 section, team을 더함 */
@Getter
@AllArgsConstructor
public class MyTaskRow {

    private Long id;
    private String title;
    private TaskStatus status;
    private LocalDate dueDate;
    private DeadlineBadge badge;
    private Section section;
    private Instant createdAt;
    private boolean canChangeStatus;
    private TeamBrief team;

    /** 내 업무 구역 (U-30) */
    public enum Section {
        OVERDUE,
        IMMINENT,
        LATER,
        DONE
    }
}
