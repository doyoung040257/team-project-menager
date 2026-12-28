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

/** 업무 (erd 3.5 task). 편집 잠금 칸 3개는 함께 비어 있거나 함께 채워집니다 */
@Entity
@Table(name = "task")
@Getter
@NoArgsConstructor
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "title", nullable = false, length = 50)
    private String title;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private TaskStatus status;

    /** null이면 미배정 */
    @Column(name = "assignee_id")
    private Long assigneeId;

    @Column(name = "creator_id", nullable = false)
    private Long creatorId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "lock_holder_id")
    private Long lockHolderId;

    @Column(name = "lock_token", length = 36)
    private String lockToken;

    @Column(name = "lock_expires_at")
    private Instant lockExpiresAt;

    /** id는 저장할 때 DB 자동 증가로 정해집니다 */
    public Task(Long teamId, String title, String description, LocalDate dueDate, TaskStatus status,
                Long assigneeId, Long creatorId, Instant createdAt) {
        this.teamId = teamId;
        this.title = title;
        this.description = description;
        this.dueDate = dueDate;
        this.status = status;
        this.assigneeId = assigneeId;
        this.creatorId = creatorId;
        this.createdAt = createdAt;
    }

    public void changeStatus(TaskStatus status) {
        this.status = status;
    }

    /** null이면 미배정 */
    public void changeAssignee(Long assigneeId) {
        this.assigneeId = assigneeId;
    }

    /** 내용 수정 (C4). 담당자는 바꾸지 않습니다(P-6) */
    public void updateContent(String title, String description, LocalDate dueDate) {
        this.title = title;
        this.description = description;
        this.dueDate = dueDate;
    }

    /** 만료되지 않은 잠금이 있는지 (만료는 요청이 올 때 시각을 비교해 판단, architecture 6.2) */
    public boolean hasActiveLock(Instant now) {
        return lockHolderId != null && lockExpiresAt.isAfter(now);
    }

    /** 다른 사람이 잡은 유효한 잠금이 있는지 */
    public boolean isLockedByOther(Long userId, Instant now) {
        return hasActiveLock(now) && !lockHolderId.equals(userId);
    }

    public void lock(Long userId, String token, Instant expiresAt) {
        this.lockHolderId = userId;
        this.lockToken = token;
        this.lockExpiresAt = expiresAt;
    }

    public void unlock() {
        this.lockHolderId = null;
        this.lockToken = null;
        this.lockExpiresAt = null;
    }
}
