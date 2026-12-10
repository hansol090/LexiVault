// [리뷰] BCrypt 해싱, 로그인 실패 메시지 통일(계정 존재 여부 노출 방지) 모두 잘 되어 있음.

package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.LoginRequest;
import com.archive.knowledgearchive.dto.LoginResponse;
import com.archive.knowledgearchive.dto.SignupRequest;
import com.archive.knowledgearchive.dto.SignupResponse;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    // 로그인 연속 실패 시 잠시 막는 장치
    private final LoginAttemptLimiter loginAttemptLimiter;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            LoginAttemptLimiter loginAttemptLimiter) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginAttemptLimiter = loginAttemptLimiter;
    }

    // 회원가입: 저장된 회원 정보를 응답 DTO로 돌려줌
    @Transactional
    public SignupResponse signup(SignupRequest request) {

        // 이메일을 정규화(공백 제거 + 소문자)해서 Test@a.com 과 test@a.com 을 같은 계정으로 취급
        String email = normalizeEmail(request.email());

        // 이미 가입된 이메일이면 409(DUPLICATE_EMAIL) 에러로 중단
        // (동시에 같은 이메일로 가입해 이 검사를 통과하더라도 DB 유니크 제약 → GlobalExceptionHandler에서 409 처리)
        if (userRepository.existsByEmail(email)) {
            throw new CustomException(ErrorCode.DUPLICATE_EMAIL);
        }

        // 비밀번호 암호화 후 회원 저장
        String encodedPassword =
                passwordEncoder.encode(request.password());

        User user = new User(
                request.name().trim(),
                email,
                encodedPassword
        );

        // 저장 후 DB가 만든 ID까지 포함해 응답 DTO로 변환
        User savedUser = userRepository.save(user);
        return new SignupResponse(savedUser.getId(), savedUser.getName(), savedUser.getEmail());
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {

        // 가입 때와 같은 방식으로 이메일을 정규화 (Test@a.com 과 test@a.com 을 같은 계정·같은 실패 횟수로 취급)
        String email = normalizeEmail(request.email());

        // 연속 실패로 잠긴 이메일이면 비밀번호를 확인하기 전에 429(LOGIN_LOCKED)로 막음
        loginAttemptLimiter.checkAllowed(email);

        // 회원을 찾고, 없으면 실패로 센 뒤 401(INVALID_CREDENTIALS) 에러 (없는 이메일도 똑같이 세서 가입 여부를 숨김)
        User user = userRepository.findByEmail(email).orElse(null);

        // 회원이 없거나 비밀번호가 틀려도 같은 401 에러 → 어느 쪽이 틀렸는지 알려주지 않아 가입 여부를 숨김
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            loginAttemptLimiter.recordFailure(email);
            throw new CustomException(ErrorCode.INVALID_CREDENTIALS);
        }

        // 로그인 성공: 그동안의 실패 횟수 초기화
        loginAttemptLimiter.recordSuccess(email);

        String token = jwtService.generateToken(
                user.getId(), user.getEmail());

        return new LoginResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                token
        );
    }

    // 이메일 정규화: 앞뒤 공백 제거 + 소문자 변환 (Locale.ROOT로 OS 언어 설정에 따라 결과가 달라지는 것을 방지)
    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
