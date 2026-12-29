package com.teamplan.service;

import com.teamplan.config.AuthCookieProperties;
import com.teamplan.config.JwtProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

/**
 * 로그인 쿠키 만들기·읽기 (architecture T-22).
 * HttpOnly(화면 JS가 못 읽음), SameSite=Strict(다른 사이트 요청에 안 실림, T-7), Path=/api.
 */
@Service
@RequiredArgsConstructor
public class AuthCookieService {

    private static final String PATH = "/api";
    private static final String SAME_SITE = "Strict";

    private final AuthCookieProperties properties;
    private final JwtProperties jwtProperties;

    /** 로그인 성공: 토큰을 담은 쿠키. 유효 시간은 토큰과 같습니다(60분, T-3) */
    public String loginCookie(String token) {
        return build(token, jwtProperties.getExpiration());
    }

    /** 로그아웃: 브라우저가 쿠키를 바로 지우게 합니다 */
    public String logoutCookie() {
        return build("", Duration.ZERO);
    }

    /** 요청의 로그인 쿠키 값. 없으면 null */
    public String readToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (properties.getName().equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String build(String value, Duration maxAge) {
        return ResponseCookie.from(properties.getName(), value)
                .httpOnly(true)
                .secure(properties.isSecure())
                .sameSite(SAME_SITE)
                .path(PATH)
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
