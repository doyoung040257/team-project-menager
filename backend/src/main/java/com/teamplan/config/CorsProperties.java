package com.teamplan.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** application.yaml의 teamplan.cors.* (architecture T-6) */
@Component
@ConfigurationProperties(prefix = "teamplan.cors")
@Getter
@Setter
public class CorsProperties {

    /** 허용할 화면 주소(Next.js). 이 밖의 Origin에서 온 요청은 403입니다(T-7) */
    private List<String> allowedOrigins = new ArrayList<>();
}
