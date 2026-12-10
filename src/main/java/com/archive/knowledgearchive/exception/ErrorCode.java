package com.archive.knowledgearchive.exception;

import org.springframework.http.HttpStatus;

// 서비스에서 발생할 수 있는 에러 종류를 한곳에 모아 둔 목록 (HTTP 상태 코드 + 사용자에게 보여줄 메시지)
public enum ErrorCode {

    // 400: 요청 값 검증 실패 (@Valid 실패, 깨진 JSON, 잘못된 경로 값 등)
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),

    // 400: 링크가 없는 자료에 링크 가져오기를 요청
    NOT_A_LINK(HttpStatus.BAD_REQUEST, "링크 자료가 아니에요."),

    // 401: 토큰이 없거나 위조·손상됨
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),

    // 401: 액세스 토큰의 유효 시간(30분)이 지남 → 프론트에서 "다시 로그인" 안내에 사용
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다. 다시 로그인해 주세요."),

    // 401: 리프레시 토큰이 없거나, 만료됐거나, 이미 쓰였거나(회전됨), 로그아웃으로 폐기됨 → 다시 로그인해야 함
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "로그인이 만료되었습니다. 다시 로그인해 주세요."),

    // 400: 비밀번호 재설정 링크가 없거나, 만료됐거나, 이미 사용됨
    INVALID_RESET_TOKEN(HttpStatus.BAD_REQUEST, "재설정 링크가 만료되었거나 이미 사용되었어요. 다시 요청해 주세요."),

    // 503: 서버에 메일 계정이 설정되지 않음 (데모 서버) → 보냈다고 거짓 안내하지 않기 위해
    MAIL_DISABLED(HttpStatus.SERVICE_UNAVAILABLE, "이 데모 서버에서는 메일 발송이 꺼져 있어요. 기능 설명은 GitHub README를 참고해 주세요."),

    // 401: 이메일 또는 비밀번호 불일치 (어느 쪽이 틀렸는지는 알려주지 않음 → 가입 여부 노출 방지)
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),

    // 429: 같은 이메일로 로그인을 연달아 실패해 잠시 막힘 (비밀번호를 계속 바꿔 넣어 보는 공격 방지, 잠금 시간은 auth.login.lock-minutes)
    LOGIN_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "로그인을 여러 번 실패했어요. 15분 뒤에 다시 시도해 주세요."),

    // 404: 토큰 속 사용자 ID에 해당하는 회원이 없음
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),

    // 404: 문서가 없거나 다른 사용자의 문서임 (존재 여부를 숨기기 위해 403 대신 404)
    DOCUMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "자료를 찾을 수 없습니다."),

    // 404: 태그가 없거나 다른 사용자의 태그임
    TAG_NOT_FOUND(HttpStatus.NOT_FOUND, "태그를 찾을 수 없습니다."),

    // 404: 복습 목록에 없는 자료에 복습 결과를 보냄
    REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "복습 목록에 없는 자료입니다."),

    // ===== 이미지 업로드 =====
    // 400: 파일이 비어 있음
    FILE_EMPTY(HttpStatus.BAD_REQUEST, "업로드할 파일이 없어요."),

    // 413: 5MB 초과
    FILE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "이미지는 5MB까지 올릴 수 있어요."),

    // 415: 이미지가 아님 (파일 앞부분으로 판별)
    UNSUPPORTED_FILE_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "PNG, JPG, GIF, WebP 이미지만 올릴 수 있어요."),

    // 404: 없는 이미지
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "이미지를 찾을 수 없어요."),

    // ===== AI 요약 =====
    // 429: 사용자 하루 AI 사용 횟수 초과
    AI_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "오늘 AI 사용 횟수를 모두 썼어요. 내일 다시 시도해 주세요."),

    // 429: Gemini 무료 등급 한도 초과 (분당·일일)
    AI_QUOTA_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "AI 서비스 사용량이 잠시 꽉 찼어요. 잠시 후 다시 시도해 주세요."),

    // 502: AI가 약속한 형식(JSON)으로 답하지 않음
    AI_BAD_RESPONSE(HttpStatus.BAD_GATEWAY, "AI 응답을 이해하지 못했어요. 다시 시도해 주세요."),

    // 503: 서버에 AI(API 키)가 설정되지 않음
    AI_DISABLED(HttpStatus.SERVICE_UNAVAILABLE, "AI 기능이 설정되지 않았어요."),

    // 503: Gemini 서버가 일시적으로 붐빔 (재시도까지 실패)
    AI_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "AI 서비스가 잠시 붐벼요. 조금 뒤에 다시 시도해 주세요."),

    // 503: AI 서비스 연결 실패·시간 초과·키 오류
    AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI 서비스에 연결하지 못했어요. 잠시 후 다시 시도해 주세요."),

    // 404: 존재하지 않는 API 주소로 요청
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 주소를 찾을 수 없습니다."),

    // 405: 주소는 맞지만 지원하지 않는 HTTP 메서드 (예: GET만 되는 곳에 DELETE)
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다."),

    // 409: 이미 가입된 이메일로 회원가입 시도
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일입니다."),

    // 409: 아직 복습할 날이 아님 (미리 눌러 단계를 올리는 것 방지)
    REVIEW_NOT_DUE(HttpStatus.CONFLICT, "아직 복습할 날이 아니에요."),

    // 409: DB 제약 조건 위반 (동시 가입으로 유니크 제약에 걸리는 경우 등)
    DATA_CONFLICT(HttpStatus.CONFLICT, "이미 존재하거나 저장할 수 없는 데이터입니다."),

    // 500: 예상하지 못한 서버 내부 오류 (내부 정보는 숨기고 일반 메시지만 전달)
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.");

    // 응답에 사용할 HTTP 상태 코드
    private final HttpStatus status;

    // 사용자에게 보여줄 기본 메시지
    private final String message;

    // enum 상수마다 상태 코드와 메시지를 저장하는 생성자
    ErrorCode(HttpStatus status, String message) {
        // 상태 코드 저장
        this.status = status;
        // 메시지 저장
        this.message = message;
    }

    // HTTP 상태 코드를 꺼내는 메서드
    public HttpStatus getStatus() {
        return status;
    }

    // 기본 메시지를 꺼내는 메서드
    public String getMessage() {
        return message;
    }
}
