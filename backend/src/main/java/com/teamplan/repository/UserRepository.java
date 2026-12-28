package com.teamplan.repository;

import com.teamplan.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

/** 계정 (erd 3.1 users) */
public interface UserRepository extends JpaRepository<User, Long> {

    /** 로그인 전 단계의 "요청한 사람". 1번 김민지(캡스톤 3조 팀장). 로그인을 붙이면 세션 사용자로 바꿉니다 */
    Long CURRENT_USER_ID = 1L;
}
