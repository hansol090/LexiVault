package com.archive.knowledgearchive.ai;

import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import org.springframework.boot.json.JsonParserFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// 모델 응답(JSON 글자) → AiResult
// AI 출력은 "믿지 않는 입력"으로 다룸: 형식이 틀려도 견디고, 길이·개수·글자를 서버가 다시 검사
public final class AiResultParser {

    // 요약 최대 길이
    public static final int MAX_SUMMARY = 600;
    // 추천 태그 최대 개수와 길이
    public static final int MAX_TAGS = 5;
    public static final int MAX_TAG_LENGTH = 20;

    private AiResultParser() {
    }

    public static AiResult parse(String text) {
        if (text == null || text.isBlank()) {
            throw new CustomException(ErrorCode.AI_BAD_RESPONSE);
        }
        // ```json ... ``` 같은 코드 블록으로 감싸 오는 경우 대비: 첫 { 부터 마지막 } 까지만
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new CustomException(ErrorCode.AI_BAD_RESPONSE);
        }
        Map<String, Object> map;
        try {
            // 스프링 부트에 들어 있는 JSON 파서 (Jackson 버전에 상관없이 동작)
            map = JsonParserFactory.getJsonParser().parseMap(text.substring(start, end + 1));
        } catch (IllegalArgumentException e) {
            // JsonParseException(깨진 JSON)은 IllegalArgumentException의 자식이라 부모 하나로 함께 잡힘
            throw new CustomException(ErrorCode.AI_BAD_RESPONSE);
        }

        // 요약: 문자열이어야 하고, 비어 있으면 실패
        Object rawSummary = map.get("summary");
        String summary = rawSummary instanceof String s ? s.trim() : "";
        if (summary.isEmpty()) {
            throw new CustomException(ErrorCode.AI_BAD_RESPONSE);
        }
        if (summary.length() > MAX_SUMMARY) {
            summary = summary.substring(0, MAX_SUMMARY);
        }

        return new AiResult(summary, cleanTags(map.get("tags")));
    }

    // 태그 정리: 문자열만, '#'·쉼표·줄바꿈 제거, 길이 제한, 대소문자 무시 중복 제거, 최대 5개
    static List<String> cleanTags(Object rawTags) {
        List<String> result = new ArrayList<>();
        // 배열 대신 "JPA, 성능" 같은 문자열로 보내는 경우도 받아 줌 (모델마다 형식을 어기는 방식이 다름)
        if (rawTags instanceof String text) {
            rawTags = Arrays.asList(text.split("[,\\n]"));
        }
        if (!(rawTags instanceof List<?> list)) {
            return result;
        }
        Set<String> seen = new HashSet<>();
        for (Object item : list) {
            if (!(item instanceof String raw)) {
                continue;
            }
            String tag = raw.replaceAll("[#,\\r\\n\\t]", " ").replaceAll("\\s+", " ").trim();
            if (tag.isEmpty() || tag.length() > MAX_TAG_LENGTH) {
                continue;
            }
            if (seen.add(tag.toLowerCase(Locale.ROOT))) {
                result.add(tag);
            }
            if (result.size() == MAX_TAGS) {
                break;
            }
        }
        return result;
    }
}
