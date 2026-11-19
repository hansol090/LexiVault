package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.TagResponse;
import com.archive.knowledgearchive.repository.TagRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// 태그 관련 비즈니스 로직
@Service
@Transactional(readOnly = true)
public class TagService {

    // 태그 조회용 리포지토리
    private final TagRepository tagRepository;

    // 생성자 주입
    public TagService(TagRepository tagRepository) {
        this.tagRepository = tagRepository;
    }

    // 내 태그 목록과 태그별 문서 수 조회
    public List<TagResponse> getMyTags(Long userId) {
        return tagRepository.findTagSummaries(userId);
    }
}
