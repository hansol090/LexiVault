package com.archive.knowledgearchive.file;

import java.util.Optional;

// 업로드를 허용하는 이미지 종류와 판별 방법
// 확장자나 브라우저가 보낸 Content-Type은 쉽게 속일 수 있으므로, 파일 앞부분의 "시그니처(매직 바이트)"로 판별
// SVG는 허용하지 않음: 글자(XML) 파일이라 안에 <script>를 넣을 수 있음 (XSS)
public enum ImageType {

    PNG("png", "image/png"),
    JPEG("jpg", "image/jpeg"),
    GIF("gif", "image/gif"),
    WEBP("webp", "image/webp");

    // 저장할 때 붙일 확장자
    private final String extension;
    // 응답할 때 보낼 Content-Type
    private final String contentType;

    ImageType(String extension, String contentType) {
        this.extension = extension;
        this.contentType = contentType;
    }

    public String getExtension() {
        return extension;
    }

    public String getContentType() {
        return contentType;
    }

    // 파일 앞부분으로 종류 판별 (해당 없으면 빈 값)
    public static Optional<ImageType> detect(byte[] bytes) {
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (startsWith(bytes, 0, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
            return Optional.of(PNG);
        }
        // JPEG: FF D8 FF
        if (startsWith(bytes, 0, 0xFF, 0xD8, 0xFF)) {
            return Optional.of(JPEG);
        }
        // GIF: "GIF87a" 또는 "GIF89a"
        if (startsWith(bytes, 0, 'G', 'I', 'F', '8') && bytes.length > 5
                && (bytes[4] == '7' || bytes[4] == '9') && bytes[5] == 'a') {
            return Optional.of(GIF);
        }
        // WebP: "RIFF" + 크기 4바이트 + "WEBP"
        if (startsWith(bytes, 0, 'R', 'I', 'F', 'F') && startsWith(bytes, 8, 'W', 'E', 'B', 'P')) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    // 확장자 → 종류 (저장된 파일을 내려줄 때 Content-Type을 정하기 위해)
    public static Optional<ImageType> fromExtension(String extension) {
        for (ImageType type : values()) {
            if (type.extension.equals(extension)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    // bytes[offset]부터가 expected와 같은지
    private static boolean startsWith(byte[] bytes, int offset, int... expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((bytes[offset + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }
}
