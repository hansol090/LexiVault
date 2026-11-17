// [리뷰] 토큰 파싱 → SecurityContext 저장 흐름 정확함. 로깅 방식과 실패 사유 전달만 다듬으면 됨.

package com.archive.knowledgearchive.config;

import com.archive.knowledgearchive.service.JwtService;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        // [리뷰:중간] System.out.println 대신 SLF4J 로거 사용 권장:
        //   private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
        //   log.debug("[JWT] 요청 경로: {}", request.getRequestURI());
        // 모든 요청마다 출력되므로 운영에서는 debug 레벨로 내려 끌 수 있어야 함.
        System.out.println("[JWT] 요청 경로: " + request.getRequestURI());
        System.out.println("[JWT] Authorization 헤더 존재: " + (header != null));

        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);

            try {
                // [리뷰:참고] subject가 숫자가 아니면 Long.valueOf가 NumberFormatException을 던지는데, IllegalArgumentException 하위 클래스라 아래 catch에서 잡힘. OK.
                Long userId = jwtService.extractUserId(token);
                System.out.println("[JWT] 토큰 검증 성공, userId: " + userId);

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                // [리뷰:참고] principal에 Long을 넣었기 때문에 컨트롤러에서 @AuthenticationPrincipal Long userId 로 받을 수 있는 것. 권한(ROLE)이 필요해지면 커스텀 principal 클래스로 확장 고려.
                                userId,
                                null,
                                Collections.emptyList()
                        );

                authentication.setDetails(
                        new WebAuthenticationDetailsSource()
                                .buildDetails(request)
                );

                SecurityContextHolder.getContext()
                        .setAuthentication(authentication);

            // [리뷰:중간] 만료 토큰(ExpiredJwtException)과 위조 토큰을 구분하지 않고 넘어가서 결국 401만 나감.
            // 프론트에서 '로그인이 만료되었습니다' 안내를 하려면 request.setAttribute("jwtError", "EXPIRED") 처럼 표시를 남기고
            // SecurityConfig의 authenticationEntryPoint에서 그 값을 읽어 메시지로 내려주는 방식 추천.
            } catch (JwtException | IllegalArgumentException e) {
            	System.out.println("[JWT] 토큰 검증 실패: "
                        + e.getClass().getSimpleName()
                        + " - " + e.getMessage());

            	
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }
}
