package com.teamplan.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 로그인 결과 (api-spec 4.2). Controller가 토큰은 HttpOnly 쿠키로, user만 응답 본문으로 보냅니다(API-7, T-22).
 * 응답 JSON으로 그대로 내보내지 않습니다
 */
@Getter
@AllArgsConstructor
public class LoginResult {

    private String accessToken;
    private MeResponse user;
}
