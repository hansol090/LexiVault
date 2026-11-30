package com.archive.knowledgearchive.controller;

import com.archive.knowledgearchive.dto.FileUploadResponse;
import com.archive.knowledgearchive.service.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

// 이미지 업로드·보기 API
@Tag(name = "파일", description = "본문에 넣을 이미지 업로드 (PNG·JPG·GIF·WebP, 5MB까지)")
@RestController
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    // 업로드 (multipart/form-data, 필드 이름 file) → 본문에 넣을 주소를 돌려줌
    @Operation(summary = "이미지 업로드", description = "파일 앞부분으로 종류를 판별합니다. 이미지가 아니면 415, 5MB 초과는 413.")
    @PostMapping(value = "/api/files", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public FileUploadResponse upload(
            @RequestParam("file") MultipartFile file,
            @Parameter(hidden = true) @AuthenticationPrincipal Long userId) {
        return fileService.upload(userId, file);
    }

    // 이미지 보기 (로그인 없이 가능: <img> 태그는 토큰을 보내지 못하므로, 추측할 수 없는 주소로 보호)
    @Operation(summary = "이미지 보기", description = "로그인 없이 볼 수 있지만 주소가 무작위 UUID라 추측할 수 없습니다.")
    @GetMapping("/api/files/{key}")
    public ResponseEntity<byte[]> view(@PathVariable("key") String key) {
        FileService.LoadedFile file = fileService.load(key);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                // 같은 주소의 내용은 절대 바뀌지 않으므로 브라우저가 오래 저장해 두게 함 (다시 받지 않음)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                // 브라우저가 내용을 보고 다른 종류(HTML 등)로 추측해 실행하지 못하게
                .header("X-Content-Type-Options", "nosniff")
                // 다운로드가 아니라 화면에 표시
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(file.bytes());
    }
}
