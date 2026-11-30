package com.archive.knowledgearchive.file;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;

// 서버 디스크에 파일 저장 (도커에서는 볼륨에 연결된 /app/uploads → 컨테이너를 새로 만들어도 유지)
@Component
public class LocalFileStorage implements FileStorage {

    // 저장 폴더 (절대 경로로 정리)
    private final Path root;

    public LocalFileStorage(@Value("${file.storage-dir:./uploads}") String storageDir) {
        this.root = Path.of(storageDir).toAbsolutePath().normalize();
        try {
            // 폴더가 없으면 만듦
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("업로드 폴더를 만들 수 없습니다: " + root, e);
        }
    }

    @Override
    public void save(String key, byte[] bytes) {
        try {
            Files.write(resolve(key), bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Optional<byte[]> load(String key) {
        try {
            return Optional.of(Files.readAllBytes(resolve(key)));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // 저장 이름 → 실제 경로 (한 번 더 방어: 결과가 저장 폴더 밖이면 거부 → ../../etc/passwd 같은 경로 조작 차단)
    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.getParent().equals(root)) {
            throw new IllegalArgumentException("잘못된 파일 이름입니다.");
        }
        return path;
    }
}
