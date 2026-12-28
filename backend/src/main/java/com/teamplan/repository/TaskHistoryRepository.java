package com.teamplan.repository;

import com.teamplan.entity.TaskHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** 변경 이력 (erd 3.7 task_history). 수정·삭제하지 않습니다. 업무를 지우면 DB가 함께 지웁니다(ON DELETE CASCADE, D-3) */
public interface TaskHistoryRepository extends JpaRepository<TaskHistory, Long> {

    /** 업무의 이력. 시간순, 같은 시각이면 id순 (api-spec 6.5) */
    List<TaskHistory> findByTaskIdOrderByCreatedAtAscIdAsc(Long taskId);
}
