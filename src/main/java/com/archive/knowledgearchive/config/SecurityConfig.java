// [리뷰] JWT 필터 + 토큰 기반 API 구성 방향 좋음.

package com.archive.knowledgearchive.config;

import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.service.JwtService;

import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.config.Customizer;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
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
    
    // API를 호출할 수 있는 프론트 주소 목록 (application.yml의 cors.allowed-origins, 쉼표로 여러 개 가능)
    // 개발: http://localhost:5173 / 운영: 환경변수 CORS_ALLOWED_ORIGINS로 배포 주소 지정
    @Value("${cors.allowed-origins}")
    private List<String> allowedOrigins;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // 허용할 프론트 주소 (코드에 고정하지 않고 설정에서 읽음)
        configuration.setAllowedOrigins(allowedOrigins);

        configuration.setAllowedMethods(
                // PATCH: 일부만 바꾸는 요청 (예: 즐겨찾기 고정 PATCH /api/documents/{id}/pin)
                List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        configuration.setAllowedHeaders(
                List.of("*"));

        // 쿠키를 함께 보내는 요청은 허용하지 않음 (토큰은 쿠키가 아니라 Authorization 헤더로 보내므로 필요 없음)
        configuration.setAllowCredentials(false);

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
            // 서버에 로그인 세션을 만들지 않음 (매 요청마다 JWT로 인증하는 무상태 방식)
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                // 회원가입·로그인은 토큰 없이 호출 가능
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/signup",
                    "/api/auth/login",
                    // 토큰 재발급·로그아웃은 액세스 토큰이 만료된 상태에서도 호출해야 하므로 공개 (리프레시 토큰 쿠키로 확인)
                    "/api/auth/refresh",
                    "/api/auth/logout",
                    // 비밀번호 찾기는 로그인할 수 없는 상태에서 쓰므로 공개 (메일 링크의 일회용 토큰으로 확인)
                    "/api/auth/password-reset/request",
                    "/api/auth/password-reset/confirm"
                ).permitAll()
                // 헬스체크는 토큰 없이 호출 가능 (배포 후 자동 점검·모니터링용, 내부 정보는 응답하지 않음)
                .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                // 업로드한 이미지 보기는 토큰 없이 (<img> 태그는 토큰을 못 보냄, 추측할 수 없는 UUID 주소로 보호)
                .requestMatchers(HttpMethod.GET, "/api/files/*").permitAll()
                // 스프링의 기본 에러 경로도 허용 (컨트롤러 밖에서 난 에러가 /error로 넘어올 때 401로 바뀌지 않도록)
                .requestMatchers("/error").permitAll()
                // API 문서 화면(Swagger UI)과 문서 데이터(/v3/api-docs)는 토큰 없이 열람 가능
                // (문서만 보이는 것이고, 실제 API 호출은 여전히 토큰이 필요함)
                .requestMatchers(
                    "/swagger-ui.html",
                    "/swagger-ui/**",
                    "/v3/api-docs/**"
                ).permitAll()
                // 그 외 모든 요청은 로그인(유효한 토큰) 필요
                .anyRequest().authenticated()
            )
            .exceptionHandling(ex -> ex
                // 토큰이 없거나 잘못된 요청이 보호된 API에 들어왔을 때 실행되는 처리
                .authenticationEntryPoint((request, response, exception) -> {
                    // JWT 필터가 남겨 둔 실패 이유 꺼내기 (만료면 TOKEN_EXPIRED, 없으면 null)
                    Object jwtError = request.getAttribute(JwtAuthenticationFilter.JWT_ERROR_ATTRIBUTE);
                    // 만료 표시가 있으면 TOKEN_EXPIRED, 그 외(토큰 없음·위조)는 UNAUTHORIZED로 응답
                    ErrorCode errorCode = (jwtError instanceof ErrorCode code) ? code : ErrorCode.UNAUTHORIZED;
                    // 401 상태 코드 설정
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    // 응답 형식을 JSON으로 지정
                    response.setContentType("application/json");
                    // 한글 메시지가 깨지지 않도록 UTF-8 지정
                    response.setCharacterEncoding("UTF-8");
                    // GlobalExceptionHandler와 같은 형식의 JSON을 직접 작성
                    // (보안 필터는 컨트롤러보다 앞에서 동작해 @RestControllerAdvice가 처리할 수 없기 때문)
                    response.getWriter().write(
                        "{\"status\":401,\"code\":\"" + errorCode.name()
                        + "\",\"message\":\"" + errorCode.getMessage() + "\"}"
                    );
                })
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
