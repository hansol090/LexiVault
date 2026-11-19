package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.dto.TagResponse;
import com.archive.knowledgearchive.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

// 태그 데이터 조회·저장
public interface TagRepository extends JpaRepository<Tag, Long> {

    // 내 태그 중에서 비교용 이름이 목록에 포함된 것들을 한 번에 조회
    // (문서에 태그 5개를 붙일 때 SELECT를 5번이 아니라 1번만 실행하기 위해 IN 조건 사용)
    List<Tag> findAllByUser_IdAndNormalizedNameIn(Long userId, Collection<String> normalizedNames);

    // 내 태그 목록 + 태그별 문서 수를 쿼리 한 번으로 조회
    // - DocumentTag와 조인해 태그별로 묶고(group by) 연결 개수를 셈(count)
    // - 일반 join(inner join)이라 어떤 문서에도 붙어 있지 않은 태그는 자연히 목록에서 빠짐
    // - 정렬: 많이 쓴 태그 먼저, 같으면 이름순
    // - select new: 엔티티 대신 TagResponse DTO로 바로 받아서 필요한 값만 조회
    @Query("""
            select new com.archive.knowledgearchive.dto.TagResponse(t.id, t.name, count(dt.id))
            from Tag t
            join DocumentTag dt on dt.tag = t
            where t.user.id = :userId
            group by t.id, t.name
            order by count(dt.id) desc, t.name asc
            """)
    List<TagResponse> findTagSummaries(@Param("userId") Long userId);
}
