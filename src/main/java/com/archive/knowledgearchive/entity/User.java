// [리뷰] 이메일 유니크 제약을 DB 레벨에 건 점 좋음(서비스의 existsByEmail만으로는 동시 가입 요청을 못 막음).
package com.archive.knowledgearchive.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(
    name = "users",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_users_email",
            columnNames = "email"
        )
    }
)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 255)
    private String email;

    // 평문 비밀번호가 아닌 BCrypt 해시를 저장할 필드
    // [리뷰:참고] 엔티티를 JSON으로 직접 내보내는 곳이 없어 @JsonIgnore는 안전장치 역할. 유지해도 무방. 권한이 필요해지면 role 컬럼(USER/ADMIN)을 여기에 추가.
    @JsonIgnore
    @Column(name = "password", nullable = false, length = 255)
    private String password;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected User() {
    }

    public User(String name, String email, String password) {
        this.name = name;
        this.email = email;
        this.password = password;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    // 비밀번호 변경 (BCrypt로 암호화된 값을 받음, 비밀번호 재설정에서 사용)
    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }
}