package com.teamplan.controller;

import com.teamplan.dto.LoginRequest;
import com.teamplan.dto.LoginResult;
import com.teamplan.dto.MeResponse;
import com.teamplan.dto.SignupRequest;
import com.teamplan.service.AuthCookieService;
import com.teamplan.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 회원가입·로그인·로그아웃·내 정보 (api-spec 4.1~4.4).
 * 로그인 토큰은 HttpOnly 쿠키로만 주고 응답 본문에는 담지 않습니다(API-7, architecture T-22)
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthCookieService authCookieService;

    @PostMapping("/signup")
    public ResponseEntity<MeResponse> signUp(@RequestBody SignupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signUp(request));
    }

    @PostMapping("/login")
    public ResponseEntity<MeResponse> login(@RequestBody LoginRequest request) {
        LoginResult result = authService.login(request);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, authCookieService.loginCookie(result.getAccessToken()))
                .body(result.getUser());
    }

    /** 로그인하지 않았거나 토큰이 만료됐어도 204 (api-spec 4.3) */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        authService.logout(authCookieService.readToken(request));
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authCookieService.logoutCookie())
                .build();
    }

    @GetMapping("/me")
    public ResponseEntity<MeResponse> me(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(authService.getMe(Long.valueOf(jwt.getSubject())));
    }
}
