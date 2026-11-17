// [리뷰] BCrypt 해싱, 로그인 실패 메시지 통일(계정 존재 여부 노출 방지) 모두 잘 되어 있음.

package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.LoginRequest;
import com.archive.knowledgearchive.dto.LoginResponse;
import com.archive.knowledgearchive.dto.SignupRequest;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.repository.UserRepository;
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

        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {

        // 이메일로 회원을 찾고, 없으면 401(INVALID_CREDENTIALS) 에러
        User user = userRepository.findByEmail(request.email().trim())
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_CREDENTIALS));

        // 비밀번호가 틀려도 같은 401 에러 → 어느 쪽이 틀렸는지 알려주지 않아 가입 여부를 숨김
        if (!passwordEncoder.matches(
                request.password(), user.getPassword())) {
            throw new CustomException(ErrorCode.INVALID_CREDENTIALS);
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
