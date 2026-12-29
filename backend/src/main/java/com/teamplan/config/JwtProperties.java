package com.teamplan.config;

import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** application.yaml의 teamplan.jwt.* (architecture T-1, T-3). 서명 키는 로그·응답에 내보내지 않습니다 */
@Component
@ConfigurationProperties(prefix = "teamplan.jwt")
@Getter
@Setter
public class JwtProperties {

    /** HS256 서명 키, Base64. 디코딩해서 32바이트 이상이어야 합니다 */
    private String secret;
    /** 토큰의 iss이자 검증할 issuer */
    private String issuer;
    /** 토큰 유효 시간. 발급 후 고정, 연장 없음 */
    private Duration expiration;
}
