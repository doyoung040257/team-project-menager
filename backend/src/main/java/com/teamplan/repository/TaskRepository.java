package com.teamplan.repository;

import com.teamplan.entity.Task;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** 업무 (erd 3.5 task) */
public interface TaskRepository extends JpaRepository<Task, Long> {

    /** 팀의 업무 전체(완료 포함). 마감일 → 등록 시각 → id 순서 (api-spec 6.3) */
    List<Task> findByTeamIdOrderByDueDateAscCreatedAtAscIdAsc(Long teamId);

    /** 담당자가 그 사람인 업무 전체(완료 포함). 마감일 → 등록 시각 → id 순서 (api-spec 6.1) */
    List<Task> findByAssigneeIdOrderByDueDateAscCreatedAtAscIdAsc(Long assigneeId);

    /** 팀의 업무 수 (500개 한도 확인용, O-7) */
    long countByTeamId(Long teamId);

    /**
     * 업무의 팀 id만 읽습니다. 업무를 바꿀 때 팀 행을 먼저 잠그려고 씁니다(잠그는 순서 team → task, T-18).
     * 업무 행을 미리 읽어 두면 잠금을 기다리는 동안 낡은 값이 남으므로 id만 읽습니다
     */
    @Query("select t.teamId from Task t where t.id = :id")
    Optional<Long> findTeamIdById(Long id);

    /** 바꿀 업무를 쓰기 잠금으로 읽습니다(SELECT … FOR UPDATE, T-18) */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Task> findWithLockById(Long id);
}
