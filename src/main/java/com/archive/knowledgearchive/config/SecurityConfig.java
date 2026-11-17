// [리뷰] JWT 필터 + 토큰 기반 API 구성 방향 좋음. 아래 /error 허용, STATELESS 명시 정도만 보완하면 됨.

package com.archive.knowledgearchive.config;

import com.archive.knowledgearchive.service.JwtService;

import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

import org.springframework.security.config.Customizer;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
    
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // [리뷰:낮음] 허용 Origin이 하드코딩. 배포 도메인이 생기면 yml(cors.allowed-origins)로 빼서 주입 권장. (vite.config.js에 proxy를 쓰면 개발 중에는 CORS 자체가 필요 없어짐)
        configuration.setAllowedOrigins(
                List.of("http://localhost:5173"));

        configuration.setAllowedMethods(
                List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));

        configuration.setAllowedHeaders(
                List.of("*"));

        // [리뷰:낮음] 토큰을 쿠키가 아니라 Authorization 헤더로 보내므로 allowCredentials(true)는 필요 없음. 쿠키를 쓰지 않는다면 false가 더 안전한 기본값.
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtService jwtService) throws Exception {

        http
        	.cors(Customizer.withDefaults())
            // [리뷰:중간] JWT 방식이면 서버 세션이 필요 없으니 STATELESS를 명시하는 걸 권장:
            // .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                // [리뷰:높음] '/error' 경로가 permitAll이 아님.
                // Spring Security 6+는 에러 포워드(/error)에도 인가를 적용하므로, 로그인 실패·이메일 중복·@Valid 실패처럼
                // 예외가 나면 /error 로 넘어가는 순간 비로그인 상태라 401로 바뀌어 버릴 가능성이 높음.
                // → 프론트에 서버 메시지 대신 'HTTP 401'만 보이는 원인. Postman으로 틀린 비밀번호 로그인 시 401 + 빈 바디인지 확인해 볼 것.
                // 해결: .requestMatchers("/error").permitAll() 추가 + @RestControllerAdvice(GlobalExceptionHandler)로
                // 예외를 400/401/409 JSON({"message": "..."})으로 직접 변환.
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/signup",
                    "/api/auth/login"
                ).permitAll()
                .anyRequest().authenticated()
            )
            .exceptionHandling(ex -> ex
                // [리뷰:낮음] sendError는 다시 /error로 포워드됨. response.setStatus(401) + JSON 바디({"message":"인증이 필요합니다."})를 직접 쓰면 프론트에서 일관되게 처리 가능.
                .authenticationEntryPoint((request, response, exception) ->
                    response.sendError(
                        HttpServletResponse.SC_UNAUTHORIZED
                    )
                )
            )
            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable())
            .addFilterBefore(
                // [리뷰:참고] 필터를 @Component가 아닌 new로 생성한 건 좋은 선택(@Component로 만들면 서블릿 필터로 이중 등록될 수 있음).
                new JwtAuthenticationFilter(jwtService),
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
