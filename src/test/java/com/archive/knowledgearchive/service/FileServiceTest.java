package com.archive.knowledgearchive.service;

import com.archive.knowledgearchive.dto.DocumentRequest;
import com.archive.knowledgearchive.dto.FileUploadResponse;
import com.archive.knowledgearchive.entity.StoredFile;
import com.archive.knowledgearchive.entity.User;
import com.archive.knowledgearchive.exception.CustomException;
import com.archive.knowledgearchive.exception.ErrorCode;
import com.archive.knowledgearchive.file.FileStorage;
import com.archive.knowledgearchive.repository.StoredFileRepository;
import com.archive.knowledgearchive.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// 이미지 업로드·보기·정리 테스트 (파일은 build/test-uploads에 실제로 저장됨)
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FileServiceTest {

    // PNG 시그니처 + 아무 내용 (실제 그림일 필요는 없음, 앞부분만 검사)
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    @Autowired
    private FileService fileService;

    @Autowired
    private DocumentService documentService;

    @Autowired
    private StoredFileRepository storedFileRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FileStorage fileStorage;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = userRepository.save(new User("owner", "owner@test.com", "encoded-password"));
    }

    @Test
    @DisplayName("PNG를 올리면 무작위 이름으로 저장되고, 그 주소로 같은 내용을 받을 수 있다")
    void uploadAndView() {
        FileUploadResponse result = fileService.upload(owner.getId(),
                new MockMultipartFile("file", "../../캡처.png", "image/png", PNG));

        // 주소: /api/files/{UUID}.png (사용자가 보낸 이름·경로는 쓰지 않음)
        assertThat(result.url()).matches("/api/files/[0-9a-f-]{36}\\.png");
        String key = result.url().substring("/api/files/".length());
        FileService.LoadedFile loaded = fileService.load(key);
        assertThat(loaded.bytes()).isEqualTo(PNG);
        assertThat(loaded.contentType()).isEqualTo("image/png");
    }

    @Test
    @DisplayName("이름·Content-Type만 이미지인 파일은 거부한다 (415)")
    void rejectsFakeImage() {
        MockMultipartFile fake = new MockMultipartFile("file", "hack.png", "image/png", "<script>alert(1)</script>".getBytes());

        assertThatThrownBy(() -> fileService.upload(owner.getId(), fake))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNSUPPORTED_FILE_TYPE);
    }

    @Test
    @DisplayName("5MB를 넘으면 거부한다 (413)")
    void rejectsTooLarge() {
        byte[] big = new byte[(int) FileService.MAX_SIZE + 1];
        System.arraycopy(PNG, 0, big, 0, PNG.length);

        assertThatThrownBy(() -> fileService.upload(owner.getId(), new MockMultipartFile("file", "big.png", "image/png", big)))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.FILE_TOO_LARGE);
    }

    @Test
    @DisplayName("경로 조작 문자가 들어간 주소나 없는 이미지는 404")
    void loadRejectsBadKeys() {
        for (String key : List.of("../application.yml", "..%2F..%2Fetc%2Fpasswd", UUID.randomUUID() + ".png")) {
            assertThatThrownBy(() -> fileService.load(key))
                    .isInstanceOf(CustomException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.FILE_NOT_FOUND);
        }
    }

    @Test
    @DisplayName("정리: 하루 지났고 어느 본문에도 없는 이미지만 지운다 (본문에 있거나 방금 올린 것은 유지)")
    void cleanUp() {
        String orphan = saveFile(LocalDateTime.now().minusDays(2));     // 오래됐고 아무 데도 없음 → 삭제
        String used = saveFile(LocalDateTime.now().minusDays(2));       // 오래됐지만 본문에 있음 → 유지
        String fresh = saveFile(LocalDateTime.now());                   // 방금 올림 (작성 중일 수 있음) → 유지
        documentService.createDocument(owner.getId(),
                new DocumentRequest("이미지 글", "![캡처](/api/files/" + used + ")", null, List.of()));

        int deleted = fileService.cleanUpUnreferenced(100);

        assertThat(deleted).isEqualTo(1);
        assertThat(storedFileRepository.findByFileKey(orphan)).isEmpty();
        assertThat(fileStorage.load(orphan)).isEmpty();
        assertThat(storedFileRepository.findByFileKey(used)).isPresent();
        assertThat(storedFileRepository.findByFileKey(fresh)).isPresent();
    }

    // 정해진 시각에 올린 것처럼 파일·정보 저장
    private String saveFile(LocalDateTime createdAt) {
        String key = UUID.randomUUID() + ".png";
        fileStorage.save(key, PNG);
        storedFileRepository.save(new StoredFile(key, owner, "a.png", "image/png", PNG.length, createdAt));
        return key;
    }
}
