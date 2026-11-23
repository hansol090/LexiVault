package com.archive.knowledgearchive.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

// 페이지 단위 목록 응답 DTO (예: 자료 20개씩 끊어서 보내기)
// 스프링의 Page 객체를 그대로 JSON으로 내보내지 않고, 프론트에 필요한 값만 정해진 모양으로 담는다
// (Page를 직접 직렬화하면 내부 구현에 따라 JSON 모양이 바뀔 수 있어 스프링도 권장하지 않음)
// 예) {"content":[...], "page":0, "size":20, "totalElements":45, "totalPages":3, "hasNext":true}
public record PageResponse<T>(
        // 이번 페이지의 데이터 목록
        List<T> content,
        // 현재 페이지 번호 (0부터 시작)
        int page,
        // 한 페이지 크기
        int size,
        // 조건에 맞는 전체 데이터 수
        long totalElements,
        // 전체 페이지 수
        int totalPages,
        // 다음 페이지가 있는지 ("더 보기" 버튼 표시 여부)
        boolean hasNext) {

    // 스프링 Page<엔티티> → PageResponse<DTO> 변환 (converter: 엔티티 하나를 DTO로 바꾸는 함수)
    public static <E, T> PageResponse<T> from(Page<E> page, Function<E, T> converter) {
        return new PageResponse<>(
                // 이번 페이지 데이터를 DTO로 변환
                page.getContent().stream().map(converter).toList(),
                // 페이지 정보 그대로 복사
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.hasNext());
    }
}
