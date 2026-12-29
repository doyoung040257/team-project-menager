package com.teamplan.service;

import com.teamplan.dto.FieldErrorItem;
import com.teamplan.dto.LoginRequest;
import com.teamplan.dto.LoginResult;
import com.teamplan.dto.MeResponse;
import com.teamplan.dto.SignupRequest;
import com.teamplan.entity.AttemptFailure;
import com.teamplan.entity.AttemptFailureId;
import com.teamplan.entity.AttemptKind;
import com.teamplan.entity.User;
import com.teamplan.repository.AttemptFailureRepository;
import com.teamplan.repository.UserRepository;
import jakarta.transaction.Transactional;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;

/**
 * 회원가입·로그인·로그아웃·내 정보 (api-spec 4.1~4.4).
 * 비밀번호·해시·토큰은 로그와 오류 응답에 넣지 않습니다. 가입으로 팀·관리자 권한을 주지 않습니다.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int EMAIL_MAX = 255;
    private static final int PASSWORD_MIN = 8;
    private static final int PASSWORD_MAX = 64;
    /** BCrypt는 72바이트 뒤를 무시하므로 그보다 긴 비밀번호는 받지 않습니다(S-19) */
    private static final int PASSWORD_MAX_BYTES = 72;
    private static final int NAME_MIN = 2;
    private static final int NAME_MAX = 20;
    /** 5번 연속 실패하면 10분 제한 (T-4) */
    private static final int MAX_LOGIN_FAILURES = 5;
    private static final Duration LOGIN_LOCK_DURATION = Duration.ofMinutes(10);
    /** `아이디@도메인.주소` 형식 (S-6) */
    private static final String EMAIL_PATTERN = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    /**
     * 없는 이메일일 때도 BCrypt 비교를 한 번 해서 응답 시간으로 가입 여부를 알 수 없게 합니다(S-1).
     * 아무 비밀번호와도 맞지 않는 무작위 값의 해시입니다
     */
    private static final String DUMMY_HASH = "$2a$10$Ngi3f7gvG7q1KfBoS5mFdOW3IKnVxK7C/TZHk8ZbPjvrd/C0PGmhu";

    private static final String DUPLICATE_EMAIL = "이미 가입된 이메일입니다";

    private final UserRepository userRepository;
    private final AttemptFailureRepository attemptFailureRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final JwtDecoder jwtDecoder;

    /** 회원가입 (api-spec 4.1). 칸별 오류를 모두 모아 400으로 보내고, 통과하면 저장합니다. 로그인 쿠키는 주지 않습니다(API-7) */
    @Transactional
    public MeResponse signUp(SignupRequest request) {
        List<FieldErrorItem> fieldErrors = new ArrayList<>();

        String email = normalizeEmail(request.getEmail());
        if (email.isEmpty()) {
            fieldErrors.add(new FieldErrorItem("email", "이메일을 입력해 주세요"));
        } else if (email.length() > EMAIL_MAX || !email.matches(EMAIL_PATTERN)) {
            fieldErrors.add(new FieldErrorItem("email", "이메일 형식이 올바르지 않습니다"));
        } else if (userRepository.findByEmail(email).isPresent()) {
            fieldErrors.add(new FieldErrorItem("email", DUPLICATE_EMAIL));
        }

        // 비밀번호는 앞뒤 공백을 지우지 않습니다
        String password = request.getPassword();
        if (!isValidPassword(password)) {
            fieldErrors.add(new FieldErrorItem("password", "8~64자, 영문과 숫자를 각각 하나 이상 넣어 주세요"));
        }
        if (request.getPasswordConfirm() == null || !request.getPasswordConfirm().equals(password)) {
            fieldErrors.add(new FieldErrorItem("passwordConfirm", "비밀번호가 일치하지 않습니다"));
        }

        String name = request.getName() == null ? "" : request.getName().trim();
        int nameLength = name.codePointCount(0, name.length());
        if (nameLength < NAME_MIN || nameLength > NAME_MAX) {
            fieldErrors.add(new FieldErrorItem("name", "이름은 2~20자로 입력해 주세요"));
        } else if (name.matches(".*[()（）].*")) {
            fieldErrors.add(new FieldErrorItem("name", "이름에는 괄호를 쓸 수 없습니다"));
        }

        // 세 동의의 오류는 agreements 한 칸으로 (ui-spec 6.2)
        if (!Boolean.TRUE.equals(request.getAgreePrivacy()) || !Boolean.TRUE.equals(request.getAgreeTerms())
                || !Boolean.TRUE.equals(request.getAgreeAge())) {
            fieldErrors.add(new FieldErrorItem("agreements", "필수 항목에 모두 동의해 주세요"));
        }

        if (!fieldErrors.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION, fieldErrors);
        }

        Instant now = Instant.now();
        User user = User.signUp(email, passwordEncoder.encode(password), name, now);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // 같은 이메일로 동시에 가입해 UNIQUE에 걸림 (architecture 3.4)
            List<FieldErrorItem> duplicate = new ArrayList<>();
            duplicate.add(new FieldErrorItem("email", DUPLICATE_EMAIL));
            throw new ApiException(ErrorCode.VALIDATION, duplicate);
        }
        return toMe(user);
    }

    /**
     * 로그인 (api-spec 4.2, T-4).
     * 실패 기록이 실패 응답과 함께 취소되지 않도록 이 메서드는 트랜잭션으로 묶지 않습니다
     * (실패 기록은 AttemptFailureRepository가 자기 트랜잭션에서 커밋).
     */
    public LoginResult login(LoginRequest request) {
        String email = normalizeEmail(request.getEmail());
        String password = request.getPassword();

        List<FieldErrorItem> fieldErrors = new ArrayList<>();
        if (email.isEmpty()) {
            fieldErrors.add(new FieldErrorItem("email", "이메일을 입력해 주세요"));
        }
        if (password == null || password.isEmpty()) {
            fieldErrors.add(new FieldErrorItem("password", "비밀번호를 입력해 주세요"));
        }
        if (!fieldErrors.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION, fieldErrors);
        }

        Instant now = Instant.now();
        // 형식이 틀린 이메일도 그대로 셉니다(S-1). 칸 길이(255)를 넘는 값은 잘라서 셉니다
        String subjectKey = email.length() > EMAIL_MAX ? email.substring(0, EMAIL_MAX) : email;
        AttemptFailureId failureId = new AttemptFailureId(AttemptKind.LOGIN, subjectKey);

        // 1. 제한 중이면 비밀번호를 확인하지 않음
        AttemptFailure failure = attemptFailureRepository.findById(failureId).orElse(null);
        if (failure != null && failure.isLocked(now)) {
            throw new ApiException(ErrorCode.LOGIN_RATE_LIMITED);
        }

        // 2. 탈퇴하지 않은 계정을 찾아 비밀번호 확인. 계정이 없어도 가짜 해시로 한 번 비교(S-1)
        User user = userRepository.findByEmail(email).orElse(null);
        boolean matched = false;
        if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTES) {
            passwordEncoder.matches("", DUMMY_HASH); // 가입할 수 없는 길이라 항상 실패, 시간만 맞춤
        } else if (user == null) {
            passwordEncoder.matches(password, DUMMY_HASH);
        } else {
            matched = passwordEncoder.matches(password, user.getPasswordHash());
        }
        if (!matched) {
            attemptFailureRepository.recordFailure(AttemptKind.LOGIN.name(), subjectKey, now,
                    now.minus(AttemptFailure.RETENTION), MAX_LOGIN_FAILURES, now.plus(LOGIN_LOCK_DURATION));
            throw new ApiException(ErrorCode.LOGIN_FAILED);
        }

        // 3. 성공: 실패 기록 지우기, 접속 신호 기록, 새 토큰
        attemptFailureRepository.deleteById(failureId);
        user.recordLogin(now);
        userRepository.save(user);
        return new LoginResult(tokenService.issue(user.getId(), now), toMe(user));
    }

    /**
     * 로그아웃 (api-spec 4.3). 쿠키의 토큰이 유효하면 그 회원의 last_seen_at을 기록합니다.
     * 토큰이 없거나 만료·위조여도 오류 없이 끝납니다(쿠키는 Controller가 지움)
     */
    @Transactional
    public void logout(String token) {
        if (token == null) {
            return;
        }
        Jwt jwt;
        try {
            jwt = jwtDecoder.decode(token);
        } catch (JwtException e) {
            return;
        }
        User user = userRepository.findById(Long.valueOf(jwt.getSubject())).orElse(null);
        if (user != null && !user.isWithdrawn()) {
            user.recordLogout(Instant.now());
        }
    }

    /** 내 정보 (api-spec 4.4). 없거나 탈퇴한 계정은 JwtUserConverter가 이미 401로 막습니다 */
    public MeResponse getMe(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
        return toMe(user);
    }

    private MeResponse toMe(User user) {
        return new MeResponse(user.getId(), user.getEmail(), user.getName());
    }

    /** 앞뒤 공백을 지우고 소문자로 (S-6) */
    private String normalizeEmail(String email) {
        if (email == null) {
            return "";
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /** 8~64자, UTF-8 72바이트 이하, 영문·숫자 각 1개 이상 (R-A2, S-19) */
    private boolean isValidPassword(String password) {
        if (password == null) {
            return false;
        }
        int length = password.codePointCount(0, password.length());
        if (length < PASSWORD_MIN || length > PASSWORD_MAX) {
            return false;
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTES) {
            return false;
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (char c : password.toCharArray()) {
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                hasLetter = true;
            }
            if (c >= '0' && c <= '9') {
                hasDigit = true;
            }
        }
        return hasLetter && hasDigit;
    }
}
