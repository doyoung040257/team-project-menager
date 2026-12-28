package com.teamplan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 변경 이력 (erd 3.7 task_history). 한 번 남기면 바꾸지 않습니다(D-3).
 * 종류마다 쓰는 칸이 달라서 종류별 생성 메서드로 만듭니다.
 */
@Entity
@Table(name = "task_history")
@Getter
@NoArgsConstructor
public class TaskHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    /** 바꾼 사람. 자동 변경이면 그 일을 일으킨 사람(S-10) */
    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "is_auto", nullable = false)
    private boolean auto;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10)
    private HistoryType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", length = 10)
    private TaskStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 10)
    private TaskStatus newStatus;

    @Column(name = "old_assignee_id")
    private Long oldAssigneeId;

    @Column(name = "new_assignee_id")
    private Long newAssigneeId;

    @Column(name = "old_due_date")
    private LocalDate oldDueDate;

    @Column(name = "new_due_date")
    private LocalDate newDueDate;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    private TaskHistory(Long taskId, Long actorId, boolean auto, HistoryType type, Instant createdAt) {
        this.taskId = taskId;
        this.actorId = actorId;
        this.auto = auto;
        this.type = type;
        this.createdAt = createdAt;
    }

    /** 등록: 처음 마감일과 처음 담당자 (S-11) */
    public static TaskHistory created(Long taskId, Long actorId, LocalDate dueDate, Long assigneeId, Instant at) {
        TaskHistory history = new TaskHistory(taskId, actorId, false, HistoryType.CREATED, at);
        history.newDueDate = dueDate;
        history.newAssigneeId = assigneeId;
        return history;
    }

    public static TaskHistory statusChanged(Long taskId, Long actorId, TaskStatus oldStatus, TaskStatus newStatus,
                                            Instant at) {
        TaskHistory history = new TaskHistory(taskId, actorId, false, HistoryType.STATUS, at);
        history.oldStatus = oldStatus;
        history.newStatus = newStatus;
        return history;
    }

    /** auto가 true면 사람이 직접 바꾼 것이 아니라 규칙으로 바뀐 것(S-10, R-M6) */
    public static TaskHistory assigneeChanged(Long taskId, Long actorId, boolean auto, Long oldAssigneeId,
                                              Long newAssigneeId, Instant at) {
        TaskHistory history = new TaskHistory(taskId, actorId, auto, HistoryType.ASSIGNEE, at);
        history.oldAssigneeId = oldAssigneeId;
        history.newAssigneeId = newAssigneeId;
        return history;
    }

    public static TaskHistory dueDateChanged(Long taskId, Long actorId, LocalDate oldDueDate, LocalDate newDueDate,
                                             Instant at) {
        TaskHistory history = new TaskHistory(taskId, actorId, false, HistoryType.DUE_DATE, at);
        history.oldDueDate = oldDueDate;
        history.newDueDate = newDueDate;
        return history;
    }
}
