package com.archive.knowledgearchive.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Swagger(OpenAPI) 문서의 기본 정보와 JWT 인증 방식을 설정하는 클래스
@Configuration
public class OpenApiConfig {

    // 문서 안에서 인증 방식을 가리킬 때 쓰는 이름
    private static final String BEARER_AUTH = "bearerAuth";

    // 문서 전체 설정
    @Bean
    public OpenAPI lexiVaultOpenApi() {
        return new OpenAPI()
                // 문서 제목·버전·설명 (Swagger UI 맨 위에 표시)
                .info(new Info()
                        .title("LexiVault API")
                        .version("v1")
                        .description("개인 지식 아카이브 LexiVault의 REST API 문서입니다. "
                                + "로그인 API로 받은 토큰을 오른쪽 위 Authorize 버튼에 넣으면 다른 API를 바로 호출해 볼 수 있습니다."))
                // "Authorization: Bearer 토큰" 방식의 JWT 인증을 문서에 등록 → Swagger UI에 Authorize 버튼이 생김
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                // 모든 API에 기본으로 이 인증을 적용 (토큰이 필요 없는 API는 컨트롤러에서 따로 해제)
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }
}
