package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DocumentRepository
        extends JpaRepository<Document, Long> {

    // 내 문서 검색 조건 (목록 조회와 개수 조회에서 똑같이 쓰도록 상수로 분리)
    // - tag가 ''(빈 문자열)이면 태그 조건 무시, 아니면 그 태그가 붙은 문서만 (exists: 중복 없이 존재 여부만 확인)
    // - type이 ''이면 무시, 'LINK'면 출처 URL이 있는 문서만, 'TEXT'면 URL이 없는 문서만, 'BROKEN'이면 깨진 링크만
    // - keyword가 ''이면 검색 조건 무시, 아니면 제목·본문·URL·태그 이름·보관한 링크 본문 중 하나라도 포함된 문서만
    // - null 대신 ''을 쓰는 이유: PostgreSQL은 "null 파라미터 is null" 비교에서 타입을 알 수 없다는 오류를 낼 수 있음
    // - like ... escape '\': 사용자가 입력한 %, _ 를 와일드카드가 아닌 일반 글자로 취급
    String SEARCH_CONDITION = """
            where d.user.id = :userId
              and (:tag = '' or exists (
                  select 1 from DocumentTag dt
                  where dt.document = d
                    and dt.tag.normalizedName = :tag
              ))
              and (:type = ''
                   or (:type = 'LINK' and d.sourceUrl is not null)
                   or (:type = 'TEXT' and d.sourceUrl is null)
                   or (:type = 'BROKEN' and exists (
                       select 1 from LinkArchive ba
                       where ba.document = d and ba.broken = true
                   )))
              and (:keyword = ''
                   or lower(d.title) like :pattern escape '\\'
                   or lower(d.content) like :pattern escape '\\'
                   or lower(d.sourceUrl) like :pattern escape '\\'
                   or exists (
                       select 1 from DocumentTag kt
                       where kt.document = d
                         and kt.tag.normalizedName like :pattern escape '\\'
                   )
                   or exists (
                       select 1 from LinkArchive la
                       where la.document = d
                         and lower(la.bodyText) like :pattern escape '\\'
                   ))
            """;

    // 조건에 맞는 내 문서를 한 페이지만 조회
    // - value: 이번 페이지 데이터 조회 (Pageable의 page·size로 limit/offset, sort로 order by가 자동으로 붙음)
    // - countQuery: 전체 개수 조회 (전체 페이지 수 계산용, 같은 조건 사용)
    // - 정렬은 서비스가 Pageable에 담아 전달 (고정 자료 먼저 → 선택한 정렬 → 마지막에 id로 순서 고정)
    // (각 문서의 태그는 default_batch_fetch_size 설정으로 IN 조건 한 번에 함께 조회됨 → fetch join이 없어 페이징이 DB에서 정상 처리됨)
    @Query(value = "select d from Document d " + SEARCH_CONDITION,
            countQuery = "select count(d) from Document d " + SEARCH_CONDITION)
    Page<Document> search(
            @Param("userId") Long userId,
            @Param("tag") String tag,
            @Param("type") String type,
            @Param("keyword") String keyword,
            @Param("pattern") String pattern,
            Pageable pageable);

    // 즐겨찾기 고정/해제는 고정 시각만 바꾸는 UPDATE 쿼리로 실행 → 바뀐 행 수 반환
    // 엔티티를 고쳐 변경 감지로 저장하면 @PreUpdate가 돌아 "최종 수정 시각"까지 바뀌므로, 쿼리로 직접 실행해 수정 시각은 그대로 둠
    // clearAutomatically: 실행 후 영속성 컨텍스트를 비워 이후 조회가 바뀐 값을 DB에서 다시 읽게 함

    // 고정: 고정 시각을 지금으로 기록
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Document d set d.pinnedAt = :pinnedAt where d.id = :id and d.user.id = :userId")
    int pin(@Param("id") Long id, @Param("userId") Long userId, @Param("pinnedAt") LocalDateTime pinnedAt);

    // 해제: 고정 시각을 비움 (null 파라미터 대신 쿼리에 null을 직접 써서 PostgreSQL 타입 추론 문제를 피함)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Document d set d.pinnedAt = null where d.id = :id and d.user.id = :userId")
    int unpin(@Param("id") Long id, @Param("userId") Long userId);

    // 특정 사용자의 문서 한 건 조회
    Optional<Document> findByIdAndUser_Id(
            Long id, Long userId);

    // 특정 사용자의 문서 삭제 (내부적으로 조회 후 엔티티 단위로 삭제하므로 서비스의 @Transactional 안에서 호출)
    long deleteByIdAndUser_Id(Long id, Long userId);

    // 정규화한 주소가 같은 내 자료 (중복 링크 확인, 여러 개면 가장 먼저 저장한 것)
    Optional<Document> findFirstByUser_IdAndNormalizedUrlOrderByIdAsc(Long userId, String normalizedUrl);

    // 보관본이 없는 링크 자료 (링크 아카이빙 이전에 저장한 자료 → 링크 검사 때 보관본을 만들어 함께 확인)
    @Query("""
            select d from Document d
            where d.sourceUrl is not null
              and not exists (select 1 from LinkArchive a where a.document = d)
            order by d.id asc
            """)
    List<Document> findLinksWithoutArchive(Pageable pageable);

    // 정규화 주소가 아직 없는 링크 자료 (이 기능 이전에 저장한 자료 → 서버 시작 때 채움)
    @Query("select d.id, d.sourceUrl from Document d where d.sourceUrl is not null and d.normalizedUrl is null")
    List<Object[]> findLinksWithoutNormalizedUrl();

    // 정규화 주소만 채우는 UPDATE (엔티티를 고치면 @PreUpdate로 수정 시각이 바뀌므로 쿼리로 직접)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Document d set d.normalizedUrl = :normalizedUrl where d.id = :id")
    int updateNormalizedUrl(@Param("id") Long id, @Param("normalizedUrl") String normalizedUrl);
}
