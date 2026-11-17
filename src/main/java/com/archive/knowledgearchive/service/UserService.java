// [리뷰] BCrypt 해싱, 로그인 실패 메시지 통일(계정 존재 여부 노출 방지) 모두 잘 되어 있음.

package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.LoginRequest;
import com.archive.knowledgearchive.dto.LoginResponse;
import com.archive.knowledgearchive.dto.SignupRequest;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.repository.UserRepository;
// [리뷰:낮음] 같은 패키지(service)라 이 import는 불필요.
import com.archive.knowledgearchive.service.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public void signup(SignupRequest request) {

        // 이메일 중복 확인
        // [리뷰:중간] trim만 하고 소문자 변환이 없어 Test@a.com 과 test@a.com 이 별도 계정으로 가입됨.
        // request.email().trim().toLowerCase(Locale.ROOT) 로 정규화하고 login()에서도 동일하게 처리 권장.
        String email = request.email().trim();

        // [리뷰:중간] existsByEmail → save 사이에 같은 이메일로 동시 요청이 오면 DB 유니크 제약에서
        // DataIntegrityViolationException 발생. 전역 예외 핸들러에서 이것도 409(CONFLICT)로 변환하면 완벽.
        if (userRepository.existsByEmail(email)) {
            // [리뷰:높음] IllegalArgumentException을 처리하는 @RestControllerAdvice가 없어 클라이언트가 이 메시지를 못 받음
            // (500, 또는 SecurityConfig 코멘트처럼 401로 바뀜). 예:
            //   DuplicateEmailException → 409, InvalidCredentialsException → 401,
            //   MethodArgumentNotValidException → 400 (필드별 메시지)
            // 으로 매핑하는 GlobalExceptionHandler 추가 권장.
            throw new IllegalArgumentException(
                    "이미 가입된 이메일입니다.");
        }

        // 비밀번호 암호화 후 회원 저장
        String encodedPassword =
                passwordEncoder.encode(request.password());

        User user = new User(
                request.name().trim(),
                email,
                encodedPassword
        );

        userRepository.save(user);
    }
    
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {

        User user = userRepository.findByEmail(request.email().trim())
                .orElseThrow(() -> new IllegalArgumentException(
                        "이메일 또는 비밀번호가 올바르지 않습니다."));

        if (!passwordEncoder.matches(
                request.password(), user.getPassword())) {
            throw new IllegalArgumentException(
                    "이메일 또는 비밀번호가 올바르지 않습니다.");
        }

        String token = jwtService.generateToken(
                user.getId(), user.getEmail());

        return new LoginResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                token
        );
    }
}
