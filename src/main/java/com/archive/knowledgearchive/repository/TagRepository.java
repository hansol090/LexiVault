package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.dto.TagResponse;
import com.archive.knowledgearchive.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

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

    // 내 태그 한 개 조회 (없거나 남의 태그면 빈 값 → 404)
    Optional<Tag> findByIdAndUser_Id(Long id, Long userId);

    // 내 태그 중 비교용 이름이 같은 태그 조회 (이름 변경 시 합칠 대상 찾기)
    Optional<Tag> findByUser_IdAndNormalizedName(Long userId, String normalizedName);

    // ===== 태그 합치기·삭제용 벌크 쿼리 =====
    // 엔티티를 하나씩 고치지 않고 DB에 바로 실행 → 자료(Document)의 @PreUpdate가 돌지 않아 "최종 수정 시각"이 그대로
    // clearAutomatically: 실행 후 1차 캐시를 비워 다음 조회가 바뀐 DB 값을 읽게 함

    // 합치기 1단계: 원래 태그(source)와 대상 태그(target)가 둘 다 붙어 있는 자료에서 source 연결을 삭제
    // (그대로 옮기면 같은 자료에 target이 두 번 붙어 (document_id, tag_id) 유니크 제약에 걸리기 때문)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from DocumentTag dt
            where dt.tag.id = :sourceId
              and dt.document.id in (
                  select dt2.document.id from DocumentTag dt2 where dt2.tag.id = :targetId
              )
            """)
    int deleteLinksAlreadyOnTarget(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);

    // 합치기 2단계: 남은 source 연결을 target으로 옮김
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update DocumentTag dt set dt.tag = :target where dt.tag.id = :sourceId")
    int moveLinks(@Param("sourceId") Long sourceId, @Param("target") Tag target);

    // 태그에 걸린 연결을 모두 삭제 (자료는 그대로, 태그만 떨어짐)
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from DocumentTag dt where dt.tag.id = :tagId")
    int deleteLinksOfTag(@Param("tagId") Long tagId);

    // 태그 행 삭제
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Tag t where t.id = :tagId")
    int deleteTagById(@Param("tagId") Long tagId);
}
