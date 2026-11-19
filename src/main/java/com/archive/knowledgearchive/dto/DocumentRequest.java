package com.archive.knowledgearchive.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

// 문서 등록·수정 요청 때 클라이언트가 보내는 값만 담는 DTO
// 엔티티 대신 이 객체로 받으면, 허용한 필드(title·content·sourceUrl·tags)만 들어오고 @Valid로 검증할 수 있다
public record DocumentRequest(

    // 제목: 비어 있거나 공백만 있으면 안 됨
    @NotBlank(message = "제목을 입력해 주세요.")
    // 제목 길이: DB 컬럼 길이(200)와 맞춤
    @Size(max = 200, message = "제목은 200자 이하여야 합니다.")
    String title,

    // 본문: DB가 TEXT 타입이라 길이 제한 없음, 비워도 됨 (링크 자료는 본문 없이 저장 가능)
    String content,

    // 출처 URL 길이: DB 컬럼 길이(2048)와 맞춤
    @Size(max = 2048, message = "URL은 2048자 이하여야 합니다.")
    // 출처 URL 형식: http:// 또는 https://로 시작해야 함 (값이 없으면 검사하지 않음)
    @Pattern(regexp = "^https?://.+", message = "URL은 http:// 또는 https://로 시작해야 합니다.")
    String sourceUrl,

    // 태그 이름 목록 (예: ["Spring", "JPA"])
    // null  → 태그를 바꾸지 않음 (태그를 모르는 화면이 수정해도 기존 태그가 지워지지 않게)
    // []    → 태그를 모두 제거
    // 태그 개수: 최대 10개
    @Size(max = 10, message = "태그는 최대 10개까지 붙일 수 있습니다.")
    List<
        // 각 태그는 비어 있으면 안 됨
        @NotBlank(message = "빈 태그는 추가할 수 없습니다.")
        // 각 태그 길이: DB 컬럼 길이(30)와 맞춤
        @Size(max = 30, message = "태그는 30자 이하여야 합니다.")
        String> tags

) {}
