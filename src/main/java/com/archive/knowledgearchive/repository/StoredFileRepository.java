package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.StoredFile;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// 업로드 파일 정보 조회·저장
public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {

    // 저장 이름으로 찾기 (이미지 내려주기)
    Optional<StoredFile> findByFileKey(String fileKey);

    // 정리 대상 후보: 기준 시각 전에 올렸고, 어느 자료 본문에도 주소가 없는 파일
    // (올린 직후 아직 저장 버튼을 안 누른 글의 이미지는 기준 시각 덕분에 지워지지 않음)
    @Query("""
            select f from StoredFile f
            where f.createdAt < :before
              and not exists (
                  select 1 from Document d
                  where d.content like concat('%', f.fileKey, '%')
              )
            order by f.id asc
            """)
    List<StoredFile> findUnreferencedBefore(@Param("before") LocalDateTime before, Pageable pageable);
}
