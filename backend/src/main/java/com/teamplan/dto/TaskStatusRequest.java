package com.teamplan.dto;

import com.teamplan.entity.TaskStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 상태 변경 요청 (api-spec 6.9). TODO·DOING·DONE이 아닌 값은 JSON을 읽을 때 400 */
@Getter
@Setter
@NoArgsConstructor
public class TaskStatusRequest {

    @NotNull(message = "상태를 선택해 주세요")
    private TaskStatus status;
}
