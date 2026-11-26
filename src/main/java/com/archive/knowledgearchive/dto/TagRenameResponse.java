package com.archive.knowledgearchive.dto;

// 태그 이름 변경 결과 DTO
// merged가 true면 같은 이름의 기존 태그에 합쳐졌다는 뜻 (id·name은 합쳐진 대상 태그)
public record TagRenameResponse(
        // 결과 태그 ID
        Long id,
        // 결과 태그 이름 (합쳐졌으면 기존 태그의 표시 이름)
        String name,
        // 다른 태그에 합쳐졌는지
        boolean merged) {
}
