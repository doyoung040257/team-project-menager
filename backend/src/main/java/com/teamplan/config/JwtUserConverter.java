package com.teamplan.config;

import com.teamplan.entity.User;
import com.teamplan.repository.UserRepository;
import java.util.ArrayList;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * 검증이 끝난 JWT를 로그인 정보로 바꿉니다. sub의 회원이 없거나 탈퇴했으면 401입니다(architecture 3.5).
 * 역할·팀 권한은 토큰에 넣지 않고 요청마다 Service가 DB로 확인하므로, 권한 목록은 비워 둡니다.
 * 로그인 정보의 이름(getName)은 회원 id 문자열(sub)입니다.
 */
@Component
@RequiredArgsConstructor
public class JwtUserConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject()); // 숫자인지는 JwtDecoder 검증에서 이미 확인
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || user.isWithdrawn()) {
            throw new InvalidBearerTokenException("사용할 수 없는 계정입니다");
        }
        return new JwtAuthenticationToken(jwt, new ArrayList<>(), jwt.getSubject());
    }
}
