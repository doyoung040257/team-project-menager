package com.teamplan.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** application.yaml의 teamplan.auth-cookie.* (architecture T-22) */
@Component
@ConfigurationProperties(prefix = "teamplan.auth-cookie")
@Getter
@Setter
public class AuthCookieProperties {

    /** 로그인 쿠키 이름 */
    private String name = "teamplan_token";
    /** HTTPS에서만 보내기. 로컬 http 개발은 false, 배포는 true */
    private boolean secure;
}
