package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.ReviewSchedule;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

// 복습 일정 조회·저장
public interface ReviewScheduleRepository extends JpaRepository<ReviewSchedule, Long> {

    // 내 자료의 복습 일정 (자료 ID + 사용자 ID가 모두 맞아야 함)
    Optional<ReviewSchedule> findByDocument_IdAndUser_Id(Long documentId, Long userId);

    // 오늘 복습할 자료 목록: 예정일이 오늘 이하인 것, 오래 밀린 것부터
    // join fetch: 목록에 제목을 보여줘야 하므로 자료를 한 번에 함께 조회 (N+1 방지)
    @Query("""
            select r from ReviewSchedule r
            join fetch r.document d
            where r.user.id = :userId and r.nextReviewOn <= :today
            order by r.nextReviewOn asc, r.id asc
            """)
    List<ReviewSchedule> findDue(@Param("userId") Long userId, @Param("today") LocalDate today, Pageable pageable);

    // 내 복습 전체 (복습 화면): 다음 복습일이 가까운 순, 제목이 필요하므로 자료를 함께 조회 (N+1 방지)
    @Query("""
            select r from ReviewSchedule r
            join fetch r.document d
            where r.user.id = :userId
            order by r.nextReviewOn asc, r.id asc
            """)
    List<ReviewSchedule> findAllWithDocument(@Param("userId") Long userId);

    // 오늘 복습할 자료 수 (사이드바 배지용, 목록 개수 제한과 상관없이 전체 개수)
    long countByUser_IdAndNextReviewOnLessThanEqual(Long userId, LocalDate today);
}
