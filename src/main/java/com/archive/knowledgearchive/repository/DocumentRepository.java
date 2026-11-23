
package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DocumentRepository
        extends JpaRepository<Document, Long> {

    // 내 문서 검색: 태그 조건과 검색어 조건을 함께 적용하고 최신순으로 정렬
    // - tag가 ''(빈 문자열)이면 태그 조건 무시, 아니면 그 태그가 붙은 문서만 (exists: 중복 없이 존재 여부만 확인)
    // - keyword가 ''이면 검색 조건 무시, 아니면 제목·본문·URL·태그 이름 중 하나라도 포함된 문서만
    // - null 대신 ''을 쓰는 이유: PostgreSQL은 "null 파라미터 is null" 비교에서 타입을 알 수 없다는 오류를 낼 수 있음
    // - like ... escape '\': 사용자가 입력한 %, _ 를 와일드카드가 아닌 일반 글자로 취급
    // (각 문서의 태그는 default_batch_fetch_size 설정으로 IN 조건 한 번에 함께 조회됨)
    @Query("""
            select d from Document d
            where d.user.id = :userId
              and (:tag = '' or exists (
                  select 1 from DocumentTag dt
                  where dt.document = d
                    and dt.tag.normalizedName = :tag
              ))
              and (:keyword = ''
                   or lower(d.title) like :pattern escape '\\'
                   or lower(d.content) like :pattern escape '\\'
                   or lower(d.sourceUrl) like :pattern escape '\\'
                   or exists (
                       select 1 from DocumentTag kt
                       where kt.document = d
                         and kt.tag.normalizedName like :pattern escape '\\'
                   ))
            order by d.createdAt desc
            """)
    List<Document> search(
            @Param("userId") Long userId,
            @Param("tag") String tag,
            @Param("keyword") String keyword,
            @Param("pattern") String pattern);

    // 특정 사용자의 문서 한 건 조회
    Optional<Document> findByIdAndUser_Id(
            Long id, Long userId);

    // [리뷰:참고] 파생 delete 쿼리는 내부적으로 SELECT 후 엔티티 단위로 DELETE함(그래서 @Transactional 필요 → 서비스에 있어서 OK).
    // 특정 사용자의 문서 삭제
    long deleteByIdAndUser_Id(Long id, Long userId);
}
