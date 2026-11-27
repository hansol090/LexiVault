package com.archive.knowledgearchive.link;

// 링크를 가져오지 못한 이유 (메시지는 그대로 화면에 보여 주므로 사용자용 문장으로 작성)
public class LinkFetchException extends RuntimeException {

    public LinkFetchException(String message) {
        super(message);
    }
}
