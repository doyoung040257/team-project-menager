package com.teamplan.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 업무 내용 수정 요청 (api-spec 6.8). 세 칸을 모두 보냅니다.
 * 제목 필수·50자와 마감일 필수만 여기서 검사하고, 설명 1,000자와 바뀐 마감일의 오늘 이후는 Service에서 검사합니다(0장 결정 2).
 */
@Getter
@Setter
@NoArgsConstructor
public class TaskUpdateRequest {

    @NotBlank(message = "제목을 입력해 주세요")
    @Size(max = 50, message = "50자 이하로 입력해 주세요")
    private String title;

    /** 빈 문자열 가능. null이면 ""로 봅니다 */
    private String description;

    @NotNull(message = "마감일을 선택해 주세요")
    private LocalDate dueDate;

    /** 편집 시작(6.6)에서 받은 토큰. 없거나 다르면 LOCK_LOST */
    private String lockToken;
}
