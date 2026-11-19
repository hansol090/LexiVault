package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

// 태그 데이터 조회·저장
public interface TagRepository extends JpaRepository<Tag, Long> {

    // 내 태그 중에서 비교용 이름이 목록에 포함된 것들을 한 번에 조회
    // (문서에 태그 5개를 붙일 때 SELECT를 5번이 아니라 1번만 실행하기 위해 IN 조건 사용)
    List<Tag> findAllByUser_IdAndNormalizedNameIn(Long userId, Collection<String> normalizedNames);

    // 내 태그 전체를 이름순으로 조회
    List<Tag> findAllByUser_IdOrderByNameAsc(Long userId);
}
