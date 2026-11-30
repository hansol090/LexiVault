package com.archive.knowledgearchive.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

// 모든 컨트롤러에서 발생한 예외를 한곳에서 받아 ErrorResponse JSON으로 바꿔 주는 클래스
// 이 클래스 덕분에 예외가 /error 로 넘어가지 않아, 서버 메시지가 그대로 프론트까지 전달된다
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 서버 콘솔에 로그를 남기기 위한 로거
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 서비스에서 직접 던진 CustomException 처리 (이메일 중복, 로그인 실패, 문서 없음 등)
    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ErrorResponse> handleCustomException(CustomException e) {
        // 예외에 담긴 에러 종류 꺼내기
        ErrorCode errorCode = e.getErrorCode();
        // 에러 종류에 맞는 상태 코드 + JSON 바디로 응답
        return toResponse(errorCode, null);
    }

    // @Valid 검증 실패 처리 (빈 이름, 이메일 형식 오류, 짧은 비밀번호 등)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        // 필드 이름 → 메시지를 입력 순서대로 담을 맵
        Map<String, String> errors = new LinkedHashMap<>();
        // 실패한 필드마다 첫 번째 메시지만 저장 (한 필드에 규칙이 여러 개 걸려도 하나만 보여줌)
        e.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        // 400 상태와 필드별 메시지를 함께 응답
        return toResponse(ErrorCode.INVALID_INPUT, errors);
    }

    // 요청 바디 JSON이 깨졌거나 타입이 맞지 않는 경우 (예: {"title": } 처럼 문법 오류)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException e) {
        // 400 입력값 오류로 응답
        return toResponse(ErrorCode.INVALID_INPUT, null);
    }

    // URL 경로 값의 타입이 맞지 않는 경우 (예: /api/documents/abc 처럼 숫자 자리에 문자)
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        // 400 입력값 오류로 응답
        return toResponse(ErrorCode.INVALID_INPUT, null);
    }

    // 존재하지 않는 주소로 요청한 경우 (아래 Exception 처리기에 걸려 500이 되지 않도록 따로 처리)
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException e) {
        // 404로 응답
        return toResponse(ErrorCode.RESOURCE_NOT_FOUND, null);
    }

    // 지원하지 않는 HTTP 메서드로 요청한 경우
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        // 405로 응답
        return toResponse(ErrorCode.METHOD_NOT_ALLOWED, null);
    }

    // DB 제약 조건 위반 (동시에 같은 이메일로 가입해 유니크 제약에 걸린 경우 등)
    // 업로드 크기 초과 (Spring의 multipart 제한에 걸림 → 컨트롤러까지 오지 않음)
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        return toResponse(ErrorCode.FILE_TOO_LARGE, null);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException e) {
        // 원인 파악용으로 서버 로그에 경고 남기기 (사용자에게는 DB 정보를 보여주지 않음)
        log.warn("DB 제약 조건 위반: {}", e.getMessage());
        // 409 충돌로 응답
        return toResponse(ErrorCode.DATA_CONFLICT, null);
    }

    // 위에서 처리하지 못한 모든 예외 (예상하지 못한 버그)
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception e) {
        // 원인을 추적할 수 있도록 스택 트레이스까지 서버 로그에 남기기
        log.error("처리되지 않은 예외 발생", e);
        // 내부 정보는 숨기고 일반 메시지로 500 응답
        return toResponse(ErrorCode.INTERNAL_ERROR, null);
    }

    // ErrorCode를 실제 HTTP 응답으로 바꾸는 공통 메서드
    private ResponseEntity<ErrorResponse> toResponse(ErrorCode errorCode, Map<String, String> errors) {
        // 에러 종류의 상태 코드를 응답 상태로, ErrorResponse를 응답 바디로 설정
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, errors));
    }
}
