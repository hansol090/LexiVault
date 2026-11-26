package com.archive.knowledgearchive.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 태그 이름 변경 요청 DTO (예: {"name": "Spring Boot"})
// 앞의 '#'은 서버에서 떼어 냄 → "#JPA"로 보내도 "JPA"
public record TagRenameRequest(
        // 새 태그 이름 (비어 있으면 400, '#' 포함 31자까지)
        @NotBlank(message = "태그 이름을 입력해 주세요.")
        @Size(max = 31, message = "태그는 30자 이하로 입력해 주세요.")
        String name) {
}
