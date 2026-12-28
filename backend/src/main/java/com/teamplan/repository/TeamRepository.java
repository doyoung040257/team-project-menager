package com.teamplan.repository;

import com.teamplan.entity.Team;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

/** 팀 (erd 3.3 team) */
public interface TeamRepository extends JpaRepository<Team, Long> {

    /** 팀 데이터를 바꾸기 전에 팀 행을 쓰기 잠금으로 읽습니다(SELECT … FOR UPDATE, architecture T-18) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Team> findWithLockById(Long id);
}
