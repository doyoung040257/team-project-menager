package com.teamplan.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 업무 등록 요청 (api-spec 6.4).
 * 제목 필수·50자와 마감일 필수만 여기서 검사하고, 나머지(설명 1,000자, 마감일 오늘 이후, 담당자)는 Service에서 검사합니다.
 * 이번 단계의 차이: 제목 길이는 앞뒤 공백을 포함해 셉니다(development-plan 0장).
 */
@Getter
@Setter
@NoArgsConstructor
public class TaskCreateRequest {

    @NotBlank(message = "제목을 입력해 주세요")
    @Size(max = 50, message = "50자 이하로 입력해 주세요")
    private String title;

    /** 없으면 "" (api-spec 6.4) */
    private String description;

    @NotNull(message = "마감일을 선택해 주세요")
    private LocalDate dueDate;

    /** 팀장만 보낼 수 있음. null이면 미배정 (P-6, API-6) */
    private Long assigneeId;
}
