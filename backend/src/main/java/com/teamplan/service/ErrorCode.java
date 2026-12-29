package com.teamplan.service;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/** 이번 단계에서 쓰는 오류 코드 (api-spec 1.5) */
@Getter
@AllArgsConstructor
public enum ErrorCode {

    VALIDATION(HttpStatus.BAD_REQUEST, "입력 내용을 확인해 주세요"),
    /** 토큰이 없거나 만료·위조됨, 탈퇴한 계정 (E-02) */
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다"),
    /** 없는 이메일·틀린 비밀번호·탈퇴한 계정을 구분하지 않음 (S-1) */
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없습니다"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "이 화면을 볼 수 없습니다. 팀을 떠났거나, 삭제되었거나, 없는 주소입니다"),
    LIMIT_EXCEEDED(HttpStatus.CONFLICT, "한도를 넘었습니다"),
    /** 다른 사람이 수정 중 (O-8). 문구는 "○○ 님이 수정 중입니다…"로 바꿔 보냅니다 */
    TASK_LOCKED(HttpStatus.CONFLICT, "다른 사람이 수정 중입니다. 수정이 끝난 뒤 다시 시도해 주세요"),
    /** 내 잠금이 풀린 뒤 저장 (O-11) */
    LOCK_LOST(HttpStatus.CONFLICT, "수정이 중단되었습니다. 새로 고친 뒤 다시 시도해 주세요"),
    /** 5번 연속 실패 후 10분 제한 (T-4). 남은 시간은 알려 주지 않음 */
    LOGIN_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "로그인 시도가 너무 많습니다. 잠시 뒤 다시 시도해 주세요"),
    PROCESS_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "처리하지 못했습니다. 아무것도 바뀌지 않았으니 다시 시도해 주세요");

    private final HttpStatus status;
    private final String defaultMessage;
}
