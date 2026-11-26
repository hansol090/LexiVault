package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.TagRenameResponse;
import com.archive.knowledgearchive.dto.TagResponse;
import com.archive.knowledgearchive.entity.Tag;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.TagRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

// 태그 관련 비즈니스 로직 (목록 조회, 이름 변경·합치기, 삭제)
@Service
@Transactional(readOnly = true)
public class TagService {

    // 태그 조회·변경용 리포지토리
    private final TagRepository tagRepository;

    // 생성자 주입
    public TagService(TagRepository tagRepository) {
        this.tagRepository = tagRepository;
    }

    // 내 태그 목록과 태그별 문서 수 조회
    public List<TagResponse> getMyTags(Long userId) {
        return tagRepository.findTagSummaries(userId);
    }

    // 태그 이름 변경
    // - 바꿀 이름이 아무 태그와도 겹치지 않거나 자기 자신이면(대소문자만 변경) → 이름만 바꿈
    // - 바꿀 이름이 이미 있는 "다른" 태그면 → 그 태그에 합침 (자료 연결을 옮기고 원래 태그는 삭제)
    @Transactional
    public TagRenameResponse renameTag(Long userId, Long tagId, String rawName) {
        // 내 태그인지 확인 (없거나 남의 태그면 404)
        Tag tag = findMyTag(tagId, userId);

        // 앞뒤 공백과 맨 앞 '#' 제거 (자료 등록 때와 같은 규칙)
        String name = rawName.trim().replaceFirst("^#", "").trim();
        if (name.isEmpty() || name.length() > Tag.MAX_NAME_LENGTH) {
            throw new CustomException(ErrorCode.INVALID_INPUT);
        }

        // 같은 비교용 이름을 가진 내 태그가 있는지
        Optional<Tag> sameName = tagRepository.findByUser_IdAndNormalizedName(userId, Tag.normalize(name));

        // 겹치는 태그가 없거나 자기 자신이면 → 이름만 변경 (변경 감지로 UPDATE)
        if (sameName.isEmpty() || sameName.get().getId().equals(tag.getId())) {
            tag.rename(name);
            return new TagRenameResponse(tag.getId(), tag.getName(), false);
        }

        // 다른 태그와 겹치면 → 그 태그(target)에 합치기
        Tag target = sameName.get();
        // 1) 두 태그가 모두 붙은 자료에서는 원래 태그 연결만 삭제 (중복 방지)
        tagRepository.deleteLinksAlreadyOnTarget(tag.getId(), target.getId());
        // 2) 나머지 연결을 대상 태그로 옮김
        tagRepository.moveLinks(tag.getId(), target);
        // 3) 이제 아무 데도 안 붙은 원래 태그 삭제
        tagRepository.deleteTagById(tag.getId());

        return new TagRenameResponse(target.getId(), target.getName(), true);
    }

    // 태그 삭제: 자료는 그대로 두고 이 태그만 모든 자료에서 떨어짐
    @Transactional
    public void deleteTag(Long userId, Long tagId) {
        // 내 태그인지 확인 (없거나 남의 태그면 404)
        Tag tag = findMyTag(tagId, userId);
        // 연결 먼저 삭제 (외래키 때문에 태그보다 먼저)
        tagRepository.deleteLinksOfTag(tag.getId());
        // 태그 삭제
        tagRepository.deleteTagById(tag.getId());
    }

    // 내 태그 한 개 찾기 (없거나 남의 태그면 404 — 존재 여부를 숨김)
    private Tag findMyTag(Long tagId, Long userId) {
        return tagRepository.findByIdAndUser_Id(tagId, userId)
                .orElseThrow(() -> new CustomException(ErrorCode.TAG_NOT_FOUND));
    }
}
