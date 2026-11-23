package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface DocumentRepository
        extends JpaRepository<Document, Long> {

    // 내 문서 검색 조건 (목록 조회와 개수 조회에서 똑같이 쓰도록 상수로 분리)
    // - tag가 ''(빈 문자열)이면 태그 조건 무시, 아니면 그 태그가 붙은 문서만 (exists: 중복 없이 존재 여부만 확인)
    // - type이 ''이면 무시, 'LINK'면 출처 URL이 있는 문서만, 'TEXT'면 URL이 없는 문서만
    // - keyword가 ''이면 검색 조건 무시, 아니면 제목·본문·URL·태그 이름 중 하나라도 포함된 문서만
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
                   or (:type = 'TEXT' and d.sourceUrl is null))
              and (:keyword = ''
                   or lower(d.title) like :pattern escape '\\'
                   or lower(d.content) like :pattern escape '\\'
                   or lower(d.sourceUrl) like :pattern escape '\\'
                   or exists (
                       select 1 from DocumentTag kt
                       where kt.document = d
                         and kt.tag.normalizedName like :pattern escape '\\'
                   ))
            """;

    // 조건에 맞는 내 문서를 한 페이지만 조회 (최신순)
    // - value: 이번 페이지 데이터 조회 (Pageable의 page·size로 limit/offset이 자동으로 붙음)
    // - countQuery: 전체 개수 조회 (전체 페이지 수 계산용, 같은 조건 사용)
    // - 정렬에 id를 함께 넣은 이유: 등록 시각이 같은 문서가 있으면 페이지마다 순서가 달라져 중복·누락이 생길 수 있음
    // (각 문서의 태그는 default_batch_fetch_size 설정으로 IN 조건 한 번에 함께 조회됨 → fetch join이 없어 페이징이 DB에서 정상 처리됨)
    @Query(value = "select d from Document d " + SEARCH_CONDITION + " order by d.createdAt desc, d.id desc",
            countQuery = "select count(d) from Document d " + SEARCH_CONDITION)
    Page<Document> search(
            @Param("userId") Long userId,
            @Param("tag") String tag,
            @Param("type") String type,
            @Param("keyword") String keyword,
            @Param("pattern") String pattern,
            Pageable pageable);

    // 특정 사용자의 문서 한 건 조회
    Optional<Document> findByIdAndUser_Id(
            Long id, Long userId);

    // 특정 사용자의 문서 삭제 (내부적으로 조회 후 엔티티 단위로 삭제하므로 서비스의 @Transactional 안에서 호출)
    long deleteByIdAndUser_Id(Long id, Long userId);
}
