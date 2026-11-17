// [리뷰] 특이사항 없음. (이메일 대소문자 정규화는 UserService 코멘트 참고)
package com.archive.knowledgearchive.repository;

import com.archive.knowledgearchive.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // 이메일로 사용자 조회
    Optional<User> findByEmail(String email);

    // 이메일 중복 여부 확인
    boolean existsByEmail(String email);
}