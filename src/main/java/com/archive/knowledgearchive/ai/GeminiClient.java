package com.archive.knowledgearchive.ai;

import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

// Google Gemini API 호출 (REST: POST /v1beta/models/{model}:generateContent)
// - API 키는 서버 환경 변수(GEMINI_API_KEY)에만 있고 브라우저로는 절대 보내지 않음
// - JSON 변환은 Spring의 RestClient에 맡김 (Spring Boot 4는 Jackson 3이라 Jackson 클래스를 직접 쓰지 않음)
@Component
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    // 5xx일 때 최대 시도 횟수 (처음 1번 + 재시도 2번)
    private static final int MAX_ATTEMPTS = 3;

    // API 키 (비어 있으면 AI 기능 꺼짐)
    private final String apiKey;

    // 사용할 모델 이름 (예: gemini-3.5-flash-lite, 환경 변수로 바꿀 수 있음)
    private final String model;

    // HTTP 클라이언트 (연결 5초, 응답 30초 제한)
    private final RestClient restClient;

    public GeminiClient(@Value("${gemini.api-key:}") String apiKey,
                        @Value("${gemini.model:gemini-3.5-flash-lite}") String model,
                        @Value("${gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        // 시간 제한을 건 JDK HttpClient 사용 (응답이 오지 않는 요청이 스레드를 계속 잡지 않게)
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        // RestClient.builder(): 스프링 프레임워크 기본 기능 (Spring Boot 4에서 자동 설정 모듈이 분리돼도 영향 없음)
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    // AI 기능을 쓸 수 있는지 (API 키가 설정됐는지)
    public boolean isEnabled() {
        return !apiKey.isEmpty();
    }

    // 사용 중인 모델 이름
    public String getModel() {
        return model;
    }

    // 프롬프트를 보내고 모델이 만든 글자를 받음 (JSON으로 답하도록 요청)
    public String generateJson(String prompt) {
        if (!isEnabled()) {
            throw new CustomException(ErrorCode.AI_DISABLED);
        }
        // 요청 본문: 프롬프트 + "JSON으로만 답하기" + 낮은 temperature(답이 들쭉날쭉하지 않게)
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of("responseMimeType", "application/json", "temperature", 0.3));
        // 일시적인 서버 오류(5xx)는 1초, 2초 기다렸다가 최대 2번 더 시도 (무료 등급은 잠깐 붐비는 일이 잦음)
        for (int attempt = 1; ; attempt++) {
            try {
                GenerateResponse response = restClient.post()
                        .uri("/models/{model}:generateContent", model)
                        // 키는 주소(쿼리)가 아니라 헤더로 → 서버 접근 로그에 남지 않음
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(GenerateResponse.class);
                return textOf(response);
            } catch (RestClientResponseException e) {
                HttpStatusCode status = e.getStatusCode();
                // 429: 무료 등급 사용량 한도 → 재시도하면 한도만 더 쓰므로 바로 안내
                if (status.value() == 429) {
                    throw new CustomException(ErrorCode.AI_QUOTA_EXCEEDED);
                }
                // 5xx: Gemini 쪽 일시 장애 → 기다렸다가 다시
                if (status.is5xxServerError()) {
                    log.warn("Gemini 일시 오류: HTTP {} (model={}, {}/{}번째 시도)", status.value(), model, attempt, MAX_ATTEMPTS);
                    if (attempt < MAX_ATTEMPTS) {
                        waitBeforeRetry(attempt);
                        continue;
                    }
                    throw new CustomException(ErrorCode.AI_BUSY);
                }
                // 그 외(잘못된 키 400·403, 없는 모델 404): 다시 해도 같으므로 재시도 없음, 원인은 로그에만
                log.warn("Gemini 호출 실패: HTTP {} (model={})", status.value(), model);
                throw new CustomException(ErrorCode.AI_UNAVAILABLE);
            } catch (ResourceAccessException e) {
                // 연결 실패·시간 초과 (30초를 이미 기다렸으므로 재시도하지 않음)
                log.warn("Gemini 연결 실패: {}", e.getMessage());
                throw new CustomException(ErrorCode.AI_UNAVAILABLE);
            }
        }
    }

    // 재시도 전 대기: 1번째 실패 후 1초, 2번째 실패 후 2초 (점점 길게 → 붐비는 서버에 부담을 덜 줌)
    private static void waitBeforeRetry(int attempt) {
        try {
            Thread.sleep(1000L * attempt);
        } catch (InterruptedException e) {
            // 서버 종료 등으로 중단되면 더 기다리지 않음
            Thread.currentThread().interrupt();
            throw new CustomException(ErrorCode.AI_BUSY);
        }
    }

    // 응답에서 글자만 꺼냄 (생각 과정 part는 제외하고 이어 붙임)
    private String textOf(GenerateResponse response) {
        if (response == null || response.candidates() == null || response.candidates().isEmpty()) {
            // 안전 필터에 막히면 candidates가 비어 올 수 있음
            throw new CustomException(ErrorCode.AI_BAD_RESPONSE);
        }
        Content content = response.candidates().get(0).content();
        if (content == null || content.parts() == null) {
            throw new CustomException(ErrorCode.AI_BAD_RESPONSE);
        }
        String text = content.parts().stream()
                .filter(part -> !Boolean.TRUE.equals(part.thought()))
                .map(Part::text)
                .filter(Objects::nonNull)
                .collect(Collectors.joining());
        // 모델의 원래 응답 (debug 레벨: 개발 환경에서만 출력, 운영에서는 자료 내용이 로그에 남지 않게 꺼 둠)
        log.debug("Gemini 원본 응답 ({}): {}", model, text);
        return text;
    }

    // ===== 응답 JSON 구조 (필요한 필드만, 나머지는 무시) =====
    @JsonIgnoreProperties(ignoreUnknown = true)
    record GenerateResponse(List<Candidate> candidates) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Candidate(Content content, String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(List<Part> parts) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Part(String text, Boolean thought) {
    }
}
