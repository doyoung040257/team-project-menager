package com.teamplan.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.teamplan.service.AuthCookieService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 인증 설정 (architecture T-1, T-3, T-6, T-7).
 * JWT(HS256)를 HttpOnly 쿠키로 받는 Stateless API입니다(T-22). 서버 세션·폼 로그인·기본 인증은 쓰지 않고,
 * Authorization 헤더는 읽지 않습니다.
 * 인증 실패(401)·접근 거부(403)는 GlobalExceptionHandler로 넘겨 api-spec 1.5와 같은 JSON으로 답합니다.
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    /** HS256 키 최소 길이 (32바이트 = 256비트) */
    private static final int MIN_SECRET_BYTES = 32;

    private final JwtProperties jwtProperties;
    private final CorsProperties corsProperties;
    private final JwtUserConverter jwtUserConverter;
    private final AuthCookieService authCookieService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) throws Exception {
        AuthenticationEntryPoint entryPoint = (request, response, exception) ->
                resolve(exceptionResolver, request, response, exception, true);
        AccessDeniedHandler accessDeniedHandler = (request, response, exception) ->
                resolve(exceptionResolver, request, response, exception, false);

        http
                // CSRF 토큰 대신 SameSite=Strict 쿠키 + CORS의 Origin 확인으로 막습니다(T-7)
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .requestCache(cache -> cache.disable())
                // 명세(api-spec 1.3)의 🔓 API만 공개, 나머지는 모두 로그인 필요
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/signup", "/api/auth/login", "/api/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/invites/*").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .bearerTokenResolver(cookieTokenResolver())
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtUserConverter))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }

    /**
     * 토큰은 로그인 쿠키에서만 읽습니다(T-22). 가입·로그인·로그아웃은 만료된 쿠키가 남아 있어도
     * 막히지 않도록 토큰을 읽지 않습니다
     */
    private BearerTokenResolver cookieTokenResolver() {
        return request -> {
            String path = request.getRequestURI();
            if (path.equals("/api/auth/signup") || path.equals("/api/auth/login") || path.equals("/api/auth/logout")) {
                return null;
            }
            return authCookieService.readToken(request);
        };
    }

    private void resolve(HandlerExceptionResolver exceptionResolver, HttpServletRequest request,
                         HttpServletResponse response, Exception exception, boolean unauthenticated) {
        if (unauthenticated) {
            response.setHeader("WWW-Authenticate", "Bearer");
        }
        exceptionResolver.resolveException(request, response, null, exception);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey()));
    }

    /** 서명(HS256), iss, exp·nbf(만료), 필수 클레임 sub(숫자)·exp·iat를 검증합니다 */
    @Bean
    public JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(secretKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(JwtValidators.createDefaultWithIssuer(jwtProperties.getIssuer()));
        validators.add(new JwtClaimValidator<String>(JwtClaimNames.SUB, sub -> sub != null && sub.matches("[0-9]{1,18}")));
        validators.add(new JwtClaimValidator<Instant>(JwtClaimNames.EXP, exp -> exp != null));
        validators.add(new JwtClaimValidator<Instant>(JwtClaimNames.IAT, iat -> iat != null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return decoder;
    }

    /**
     * 현재 Next.js 주소, 필요한 메서드와 헤더만 허용합니다(T-6). 화면은 같은 출처 프록시로 쿠키를 보내므로
     * 다른 출처의 credentials는 허용하지 않고, 허용하지 않은 Origin의 요청은 403입니다(T-7)
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(corsProperties.getAllowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PATCH", "DELETE"));
        config.setAllowedHeaders(List.of("Content-Type"));
        config.setAllowCredentials(false);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    private SecretKey secretKey() {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("teamplan.jwt.secret이 설정되지 않았습니다");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(secret.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("teamplan.jwt.secret은 Base64여야 합니다");
        }
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("teamplan.jwt.secret은 32바이트 이상이어야 합니다");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
}
