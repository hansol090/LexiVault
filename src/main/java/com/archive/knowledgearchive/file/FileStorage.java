package com.archive.knowledgearchive.file;

import java.util.Optional;

// 파일 저장소 (어디에 저장하는지는 구현체가 결정)
// 지금은 서버 디스크(LocalFileStorage), 나중에 S3로 바꿀 때는 이 인터페이스의 구현체만 새로 만들면 됨
public interface FileStorage {

    // 저장 (key: 저장 이름, 예: 3f9a....png)
    void save(String key, byte[] bytes);

    // 읽기 (없으면 빈 값)
    Optional<byte[]> load(String key);

    // 삭제 (없어도 오류 아님)
    void delete(String key);
}
