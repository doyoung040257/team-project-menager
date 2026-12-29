package com.teamplan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 연속 실패 기록 (erd 3.2 attempt_failure). 사용자와 FK로 잇지 않습니다(가입하지 않은 이메일도 셈, S-1).
 * 실패 횟수는 AttemptFailureRepository.recordFailure 한 문장으로만 올립니다(동시 요청 대비)
 */
@Entity
@Table(name = "attempt_failure")
@IdClass(AttemptFailureId.class)
@Getter
@NoArgsConstructor
public class AttemptFailure {

    /** 24시간이 지난 기록은 없는 것으로 봅니다(O-12) */
    public static final Duration RETENTION = Duration.ofHours(24);

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 20)
    private AttemptKind kind;

    @Id
    @Column(name = "subject_key", nullable = false, length = 255)
    private String subjectKey;

    @Column(name = "fail_count", nullable = false)
    private int failCount;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "last_failed_at", nullable = false)
    private Instant lastFailedAt;

    /** 지금 제한 중인지 (T-4) */
    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now) && lastFailedAt.isAfter(now.minus(RETENTION));
    }
}
