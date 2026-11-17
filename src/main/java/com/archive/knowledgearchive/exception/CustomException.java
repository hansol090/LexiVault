package com.archive.knowledgearchive.exception;

// 서비스 규칙 위반(이메일 중복, 문서 없음 등)을 알리는 예외. 어떤 에러인지는 ErrorCode로 구분한다
// RuntimeException을 상속했기 때문에 @Transactional 메서드 안에서 던지면 자동으로 롤백된다
public class CustomException extends RuntimeException {

    // 이 예외가 나타내는 에러 종류
    private final ErrorCode errorCode;

    // ErrorCode를 받아 예외를 만드는 생성자
    public CustomException(ErrorCode errorCode) {
        // ErrorCode의 메시지를 예외 메시지로도 사용 (서버 로그에 그대로 찍힘)
        super(errorCode.getMessage());
        // 에러 종류 저장
        this.errorCode = errorCode;
    }

    // 전역 예외 처리기에서 에러 종류를 꺼낼 때 사용하는 메서드
    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
