package com.teamplan.repository;

import com.teamplan.entity.AttemptFailure;
import com.teamplan.entity.AttemptFailureId;
import jakarta.transaction.Transactional;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 연속 실패 기록 (erd 3.2) */
public interface AttemptFailureRepository extends JpaRepository<AttemptFailure, AttemptFailureId> {

    /**
     * 실패 한 번을 문장 하나로 기록합니다(erd 3.2: 읽고 저장하면 동시 요청이 같은 값을 읽음).
     * 행이 없으면 1로 만들고, 있으면 1을 더합니다. 제한이 끝났거나 24시간이 지난 행은 1부터 다시 셉니다.
     * 올린 값이 maxFailures 이상이면 lockUntil까지 제한합니다. MySQL은 앞의 대입 결과를 뒤에서 씁니다.
     * 로그인이 실패로 끝나도 남아야 하므로 자기 트랜잭션에서 커밋합니다
     */
    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO attempt_failure (kind, subject_key, fail_count, locked_until, last_failed_at)
            VALUES (:kind, :subjectKey, 1, NULL, :now)
            ON DUPLICATE KEY UPDATE
              fail_count = IF((locked_until IS NOT NULL AND locked_until <= :now) OR last_failed_at < :resetBefore,
                              1, fail_count + 1),
              locked_until = IF(fail_count >= :maxFailures, :lockUntil, NULL),
              last_failed_at = :now
            """, nativeQuery = true)
    void recordFailure(@Param("kind") String kind, @Param("subjectKey") String subjectKey, @Param("now") Instant now,
                       @Param("resetBefore") Instant resetBefore, @Param("maxFailures") int maxFailures,
                       @Param("lockUntil") Instant lockUntil);
}
