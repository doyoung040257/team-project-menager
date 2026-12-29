package com.teamplan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 계정 (erd 3.1 users). 탈퇴하면 email·passwordHash·name이 비고 행은 남습니다(R-A4) */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Column(name = "name", length = 20)
    private String name;

    @Column(name = "agreed_at", nullable = false)
    private Instant agreedAt;

    @Column(name = "last_heartbeat_at")
    private Instant lastHeartbeatAt;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "withdrawn_at")
    private Instant withdrawnAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /**
     * 회원가입 (A1). 동의 시각은 세 동의를 함께 받은 지금(T-14), 접속 신호도 지금입니다(api-spec 4.1).
     * 이메일은 소문자, 비밀번호는 BCrypt 해시로 받습니다. 팀·관리자 권한은 여기서 주지 않습니다
     */
    public static User signUp(String email, String passwordHash, String name, Instant now) {
        User user = new User();
        user.email = email;
        user.passwordHash = passwordHash;
        user.name = name;
        user.agreedAt = now;
        user.lastHeartbeatAt = now;
        user.createdAt = now;
        return user;
    }

    /** 로그인 성공 (api-spec 4.2) */
    public void recordLogin(Instant now) {
        this.lastHeartbeatAt = now;
    }

    /** 로그아웃 (api-spec 4.3). 이 뒤로는 "접속 중"이 아닙니다 */
    public void recordLogout(Instant now) {
        this.lastSeenAt = now;
    }

    public boolean isWithdrawn() {
        return withdrawnAt != null;
    }
}
