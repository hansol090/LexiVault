package com.archive.knowledgearchive.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.Map;

// 모든 에러 응답에 공통으로 쓰는 JSON 형식
// 예) {"status":409,"code":"DUPLICATE_EMAIL","message":"이미 가입된 이메일입니다.","timestamp":"2026-11-17T15:40:00"}
// 값이 null인 필드(errors 등)는 JSON에서 아예 빼고 보낸다
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        // HTTP 상태 코드 숫자 (예: 404)
        int status,
        // 에러 종류 이름 (예: DOCUMENT_NOT_FOUND) → 프론트에서 상황별로 분기할 때 사용
        String code,
        // 사용자에게 보여줄 메시지
        String message,
        // 입력값 검증 실패 시 필드별 메시지 (예: {"email": "이메일 형식이 올바르지 않습니다."})
        Map<String, String> errors,
        // 에러가 발생한 시각
        LocalDateTime timestamp) {

    // ErrorCode 하나로 에러 응답을 만드는 메서드
    public static ErrorResponse of(ErrorCode errorCode) {
        // 필드별 메시지 없이 생성
        return of(errorCode, null);
    }

    // 필드별 검증 메시지까지 담아 에러 응답을 만드는 메서드
    public static ErrorResponse of(ErrorCode errorCode, Map<String, String> errors) {
        return new ErrorResponse(
                // 상태 코드를 숫자로 변환 (HttpStatus.CONFLICT → 409)
                errorCode.getStatus().value(),
                // enum 상수 이름을 에러 코드로 사용
                errorCode.name(),
                // 기본 메시지
                errorCode.getMessage(),
                // 필드별 메시지 (없으면 null → JSON에서 생략)
                errors,
                // 현재 시각
                LocalDateTime.now());
    }
}
