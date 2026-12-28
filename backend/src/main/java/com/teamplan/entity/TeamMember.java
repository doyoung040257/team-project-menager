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
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 멤버십 (erd 3.4 team_member). leftAt이 있으면 떠난 팀원.
 * 팀장 1명 제약용 생성 컬럼 leader_team_id는 DB 전용이라 매핑하지 않습니다(DB-6)
 */
@Entity
@Table(name = "team_member")
@Getter
@NoArgsConstructor
public class TeamMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 10)
    private TeamRole role;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    public boolean isCurrent() {
        return leftAt == null;
    }

    public boolean isLeader() {
        return isCurrent() && role == TeamRole.LEADER;
    }
}
