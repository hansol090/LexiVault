package com.archive.knowledgearchive.link;

// 링크를 가져오지 못한 이유 (메시지는 그대로 화면에 보여 주므로 사용자용 문장으로 작성)
public class LinkFetchException extends RuntimeException {

    // 실패 종류: 깨진 링크로 볼지 판단하는 데 사용
    public enum Reason {
        // 사이트·페이지가 없음 (404·410·5xx, 연결 실패, 시간 초과, 도메인 없음) → 깨진 링크 신호
        UNREACHABLE,
        // 페이지는 있지만 로봇 접근을 막음 (401·403·429 등) → 깨진 것으로 보지 않음
        RESTRICTED,
        // HTML이 아님 (PDF·이미지 등) → 링크는 살아 있음
        NOT_HTML,
        // 보안상 가져오지 않는 주소 (내부망, 이상한 포트·형식)
        BLOCKED
    }

    // 실패 종류
    private final Reason reason;

    // 종류를 정하지 않으면 BLOCKED (보안 검사·형식 오류에서 주로 사용)
    public LinkFetchException(String message) {
        this(message, Reason.BLOCKED);
    }

    public LinkFetchException(String message, Reason reason) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    // 깨진 링크로 의심할 만한 실패인지
    public boolean isBrokenSignal() {
        return reason == Reason.UNREACHABLE;
    }
}
