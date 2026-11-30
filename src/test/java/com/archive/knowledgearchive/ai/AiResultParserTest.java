package com.archive.knowledgearchive.ai;

import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// AI 응답 파서 단위 테스트: AI 출력은 믿지 않는 입력이므로 이상한 응답에도 견디는지 확인
class AiResultParserTest {

    @Test
    @DisplayName("정상 JSON에서 요약과 태그를 꺼낸다")
    void parsesValidJson() {
        AiResult result = AiResultParser.parse("{\"summary\": \"N+1 문제를 fetch join으로 해결한다.\", \"tags\": [\"JPA\", \"성능\"]}");

        assertThat(result.summary()).isEqualTo("N+1 문제를 fetch join으로 해결한다.");
        assertThat(result.tags()).containsExactly("JPA", "성능");
    }

    @Test
    @DisplayName("```json 코드 블록으로 감싸 와도 읽는다")
    void parsesCodeFence() {
        AiResult result = AiResultParser.parse("```json\n{\"summary\": \"요약\", \"tags\": []}\n```");

        assertThat(result.summary()).isEqualTo("요약");
        assertThat(result.tags()).isEmpty();
    }

    @Test
    @DisplayName("태그는 '#'을 떼고, 너무 길거나 문자열이 아니거나 중복(대소문자 무시)이면 버리며 최대 5개")
    void cleansTags() {
        AiResult result = AiResultParser.parse("""
                {"summary": "요약", "tags": ["#Spring", "spring", 123, "이건 스무 글자를 훌쩍 넘어가는 아주 아주 긴 태그 이름", "JPA", "A", "B", "C", "D"]}
                """);

        assertThat(result.tags()).containsExactly("Spring", "JPA", "A", "B", "C");
    }

    @Test
    @DisplayName("태그를 배열이 아닌 쉼표 문자열로 보내도 나눠서 받는다")
    void parsesCommaSeparatedTags() {
        AiResult result = AiResultParser.parse("{\"summary\": \"요약\", \"tags\": \"JPA, 성능,#Spring\"}");

        assertThat(result.tags()).containsExactly("JPA", "성능", "Spring");
    }

    @Test
    @DisplayName("요약이 없거나 JSON이 아니면 AI_BAD_RESPONSE")
    void rejectsBadResponse() {
        assertThatThrownBy(() -> AiResultParser.parse("죄송하지만 요약할 수 없어요."))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.AI_BAD_RESPONSE);
        assertThatThrownBy(() -> AiResultParser.parse("{\"tags\": [\"JPA\"]}"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.AI_BAD_RESPONSE);
    }

    @Test
    @DisplayName("요약은 600자까지만 저장한다")
    void cutsLongSummary() {
        String longText = "가".repeat(800);
        AiResult result = AiResultParser.parse("{\"summary\": \"" + longText + "\", \"tags\": []}");

        assertThat(result.summary()).hasSize(AiResultParser.MAX_SUMMARY);
    }
}
