package com.teamplan.repository;

import com.teamplan.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 계정 (erd 3.1 users) */
public interface UserRepository extends JpaRepository<User, Long> {

    /** 탈퇴한 계정은 email이 NULL이라 찾지 않습니다(S-5) */
    Optional<User> findByEmail(String email);
}
