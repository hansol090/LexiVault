# LexiVault

> 공부하며 모은 글과 링크를 저장하고, **태그·검색으로 다시 찾고, 복습 주기에 맞춰 다시 보는** 개인 지식 아카이브

[![CI/CD](https://github.com/hansol090/LexiVault/actions/workflows/ci-cd.yml/badge.svg)](https://github.com/hansol090/LexiVault/actions/workflows/ci-cd.yml)

- **서비스 주소**: http://3.24.223.58 (회원가입 후 바로 사용할 수 있어요)
- **개발 기간**: 2026.10 ~ 2026.11 (1인 개발)
- **역할**: 기획, 백엔드, 프론트엔드, 배포·CI/CD 전부

<br>

## 화면

| 대시보드 (태그·검색·고정) | 자료 상세 (Markdown·AI 요약) |
|:---:|:---:|
| ![대시보드](docs/images/dashboard.png) | ![자료 상세](docs/images/detail.png) |
| **작성 (Markdown·캡처 붙여넣기)** | **복습 목록 (간격 반복)** |
| ![작성](docs/images/editor.png) | ![복습](docs/images/review.png) |

<br>

## 주요 기능

**자료 관리**
- 텍스트 자료와 링크 자료 등록·조회·수정·삭제, **내 자료만** 접근 가능
- **Markdown** 작성·미리보기 (DOMPurify로 XSS 방어)
- **이미지 첨부**: 캡처를 `Ctrl+V`로 붙여넣기, 끌어다 놓기, 버튼 업로드
- 중요한 자료 **고정**, 최신순·오래된순·제목순·최근 수정순 정렬

**찾기**
- 제목·본문·URL·태그·**보관한 링크 본문**까지 통합 검색, 태그·유형 필터, 20개씩 페이징
- 필터 상태를 URL에 저장 (새로고침·뒤로 가기에도 유지)
- **태그 관리**: 이름 변경(같은 이름이 있으면 합치기), 삭제

**링크 아카이빙**
- 링크를 저장하면 백그라운드에서 페이지 제목·설명·대표 이미지·본문을 가져와 보관 (원본이 사라져도 내용 유지)
- 매일 새벽 **깨진 링크 검사**, 같은 링크를 다시 저장하려 하면 중복 안내
- **웹 클리퍼**(북마클릿): 보고 있는 페이지를 한 번에 저장, 봇을 막는 사이트는 브라우저가 읽은 미리보기로 대체

**학습**
- **복습**: 1 → 3 → 7 → 14 → 30 → 60일 간격 반복, 오늘 복습할 자료 알림, 전체 복습 목록
- **AI 요약·태그 추천** (Google Gemini): 세 문장 요약과 태그 제안, 사용자가 골라서 적용

**인증**
- 회원가입·로그인, JWT 액세스 토큰 + **리프레시 토큰**(만료 시 자동 재발급, 로그아웃 시 폐기)
- **로그인 상태 유지** 선택: 체크하면 14일, 안 하면 브라우저를 닫을 때 로그아웃 (서버 쪽 유효 기간도 하루)
- **비밀번호 찾기**: 30분짜리 일회용 재설정 링크를 메일로 발송 (Gmail SMTP), 바꾸면 모든 기기에서 로그아웃
  > ※ 데모 서버에는 메일 계정을 연결하지 않아 발송이 꺼져 있습니다(화면에 안내 표시). `MAIL_USERNAME`, `MAIL_PASSWORD`를 설정하면 동작하며, 로컬(dev)에서는 링크가 콘솔에 출력됩니다.

<br>

## 기술 스택

| 영역 | 기술 |
|---|---|
| Backend | Java 17, Spring Boot 4.1, Spring Security, Spring Data JPA (Hibernate), JWT(jjwt), Flyway, jsoup |
| Frontend | Vue 3 (Composition API, `<script setup>`), Vue Router, Vite, marked + DOMPurify |
| Database | PostgreSQL 16 (테스트: H2) |
| AI | Google Gemini API (REST, `RestClient`) |
| Infra | Docker, Docker Compose, Nginx, AWS EC2 |
| CI/CD | GitHub Actions (GitHub 호스팅 러너 + 자가 호스팅 러너) |
| Docs·Test | springdoc-openapi (Swagger UI), JUnit 5, MockMvc, Mockito, AssertJ |

<br>

## 아키텍처

```mermaid
flowchart LR
    user["사용자 브라우저"] -->|"HTTP :80"| nginx

    subgraph ec2["AWS EC2 (Docker Compose)"]
        nginx["frontend 컨테이너<br/>Nginx + Vue 빌드 파일"]
        backend["backend 컨테이너<br/>Spring Boot"]
        db[("db 컨테이너<br/>PostgreSQL + 볼륨")]
        files[("uploads 볼륨<br/>업로드 이미지")]
        runner["GitHub Actions<br/>자가 호스팅 러너"]
        nginx -->|"/api 리버스 프록시"| backend
        backend -->|"JPA / Flyway"| db
        backend --> files
        runner -->|"docker compose up --build"| backend
    end

    backend -->|"요약 요청"| gemini["Google Gemini API"]
    backend -->|"링크 가져오기<br/>(SSRF 차단)"| web["외부 웹 페이지"]
    github["GitHub<br/>push · CI(테스트·빌드)"] -.->|"러너가 작업을 받아 감"| runner
```

- 브라우저는 **Nginx 하나만** 봅니다. 화면과 API가 같은 주소라 CORS 문제가 없고, 백엔드·DB 포트는 외부에 열지 않습니다.
- 보안 그룹은 **HTTP(80)만 공개**, SSH(22)는 관리자 IP와 AWS EC2 Instance Connect로 제한합니다.
- 비밀값(DB 비밀번호, JWT 키, Gemini API 키)은 서버의 `.env`로만 주입하고 저장소에 올리지 않습니다.

<br>

## ERD

```mermaid
erDiagram
    USERS ||--o{ DOCUMENTS : "작성"
    USERS ||--o{ TAGS : "소유"
    USERS ||--o{ REFRESH_TOKENS : "로그인 세션"
    USERS ||--o{ STORED_FILES : "업로드"
    USERS ||--o{ PASSWORD_RESET_TOKENS : "비밀번호 재설정"
    DOCUMENTS ||--o{ DOCUMENT_TAGS : "태그 연결"
    TAGS ||--o{ DOCUMENT_TAGS : "자료 연결"
    DOCUMENTS ||--o| LINK_ARCHIVES : "링크 보관본"
    DOCUMENTS ||--o| REVIEW_SCHEDULES : "복습 일정"
    DOCUMENTS ||--o| AI_SUMMARIES : "AI 요약"

    USERS {
        bigint id PK
        varchar email UK "소문자로 정규화"
        varchar password "BCrypt 해시"
    }
    DOCUMENTS {
        bigint id PK
        bigint user_id FK
        varchar title
        text content "Markdown"
        varchar source_url "링크 자료만"
        varchar normalized_url "중복 확인용"
        timestamp pinned_at "고정 시각"
    }
    TAGS {
        bigint id PK
        bigint user_id FK
        varchar name "표시용"
        varchar normalized_name "(user_id, normalized_name) UNIQUE"
    }
    DOCUMENT_TAGS {
        bigint document_id FK
        bigint tag_id FK "(document_id, tag_id) UNIQUE"
    }
    REFRESH_TOKENS {
        bigint user_id FK
        varchar token_hash "SHA-256 (원문 저장 안 함)"
        timestamp expires_at
        boolean remember_me "로그인 상태 유지"
    }
    PASSWORD_RESET_TOKENS {
        bigint user_id FK
        varchar token_hash "SHA-256, 1회용"
        timestamp expires_at "30분"
    }
    LINK_ARCHIVES {
        bigint document_id FK
        varchar status "PENDING / SUCCESS / FAILED"
        text body_text "보관한 본문"
        boolean broken "깨진 링크"
    }
    REVIEW_SCHEDULES {
        bigint document_id FK
        int review_step "간격 단계"
        date next_review_on
    }
    AI_SUMMARIES {
        bigint document_id FK
        varchar summary
        varchar source_hash "요약 당시 내용 지문"
    }
    STORED_FILES {
        bigint user_id FK
        varchar file_key UK "UUID + 확장자"
        varchar content_type
    }
```

- 문서↔태그 다대다 관계는 `@ManyToMany` 대신 **연결 엔티티(DocumentTag)** 로 풀었습니다.
- 스키마는 **Flyway**(V1 ~ V10)로 버전 관리합니다. 운영은 `ddl-auto: validate`라 엔티티와 스키마가 다르면 서버가 시작되지 않습니다.

<br>

## API

| 영역 | 메서드 · 경로 | 설명 |
|---|---|---|
| 인증 | `POST /api/auth/signup` · `login` · `refresh` · `logout` | 회원가입, 로그인(상태 유지 선택), 토큰 재발급, 로그아웃 |
| | `POST /api/auth/password-reset/request` · `confirm` | 재설정 메일 요청(항상 204), 새 비밀번호 설정 |
| 자료 | `GET /api/documents?tag=&type=&q=&sort=&page=` | 목록 (필터·검색·정렬·페이징) |
| | `POST /api/documents`, `GET/PUT/DELETE /api/documents/{id}` | 등록, 상세·수정·삭제 |
| | `PATCH /api/documents/{id}/pin` | 고정 / 해제 |
| 태그 | `GET /api/tags`, `PATCH/DELETE /api/tags/{id}` | 태그별 자료 수, 이름 변경·합치기, 삭제 |
| 링크 | `GET/POST /api/documents/{id}/archive` | 보관본 조회, 다시 가져오기 |
| | `PUT /api/documents/{id}/archive/preview` | 웹 클리퍼 미리보기 저장 |
| | `GET /api/documents/duplicate?url=` | 이미 저장한 링크인지 확인 |
| 복습 | `GET/PUT/DELETE /api/documents/{id}/review` | 복습 상태, 시작, 중단 |
| | `POST /api/documents/{id}/review/result` | 기억함 / 잊음 기록 |
| | `GET /api/reviews/today`, `GET /api/reviews` | 오늘 복습, 전체 복습 목록 |
| AI | `GET/POST /api/documents/{id}/ai-summary` | 요약 조회, 만들기 |
| 파일 | `POST /api/files`, `GET /api/files/{key}` | 이미지 업로드, 보기 |
| 기타 | `GET /api/health` | 서버·DB 상태 (200 UP / 503 DOWN) |

회원가입·로그인 관련, 헬스체크, 이미지 보기를 제외한 모든 API는 로그인이 필요하며, 에러는 모두 같은 형식으로 응답합니다.

```json
{ "status": 400, "code": "INVALID_INPUT", "message": "입력값이 올바르지 않습니다.", "errors": { "title": "제목을 입력해 주세요." } }
```

<br>

## 기술적 고민과 해결

### 1. 목록 조회 N+1 문제: 쿼리 12개 → 3개
- **문제**: 목록에서 각 자료의 태그를 지연 로딩하면서 자료 수만큼 추가 쿼리 발생 (Hibernate 통계로 측정)
- **선택지**: 컬렉션 fetch join은 페이징과 함께 쓰면 전체를 메모리에 올려 자르는 문제가 있음
- **해결**: `default_batch_fetch_size`로 지연 로딩을 IN 조건으로 묶음 → 자료 수와 관계없이 **3개**, 페이징은 DB에서 그대로 처리

### 2. 링크 가져오기와 SSRF
- 서버가 사용자가 준 주소로 요청을 보내므로, `http://169.254.169.254`(클라우드 메타데이터)나 내부망 주소를 넣으면 서버 안쪽을 들여다볼 수 있음
- 도메인의 **모든 IP를 확인**해 사설·루프백·링크 로컬 대역을 차단, 리다이렉트는 자동으로 따라가지 않고 **한 번 이동할 때마다 다시 검사**, 포트 80/443만 허용, 크기·시간 제한
- 저장 응답을 늦추지 않도록 `@TransactionalEventListener(AFTER_COMMIT)` + `@Async`로 커밋 후 백그라운드 실행, 네트워크 요청 동안에는 트랜잭션을 열지 않음 (커넥션 풀 보호)
- 봇을 막는 사이트(403)는 우회하지 않고, 웹 클리퍼가 브라우저에서 읽은 미리보기를 받도록 설계

### 3. AI 응답을 믿지 않기
- 모델 출력은 **외부 입력**으로 취급: JSON 앞뒤 설명 제거, 요약 길이·태그 개수·글자 수 검증, 화면에는 텍스트로만 표시
- 자료 본문에 섞인 지시문(프롬프트 인젝션)은 따르지 않도록 프롬프트에서 분리, 추천 태그는 사용자가 눌러야 적용
- 요약 당시 내용의 **SHA-256 지문**을 저장해 내용이 바뀌었을 때만 "다시 만들기" 안내 (태그만 바꿨을 때는 그대로)
- 5xx는 짧은 간격으로 재시도, 429(한도 초과)는 재시도하지 않음, 사용자별 하루 호출 횟수 제한

### 4. 이미지 업로드 보안
- 확장자·`Content-Type`은 조작할 수 있으므로 **파일 앞부분(매직 바이트)** 으로 PNG·JPEG·GIF·WebP만 허용, 스크립트를 담을 수 있는 SVG는 거부
- 저장 이름은 서버가 정한 **UUID**(경로 조작 방지), 응답에 `nosniff`
- `<img>`는 토큰을 보낼 수 없어 보기 주소는 공개하되 추측할 수 없는 주소로 보호, 쓰지 않는 이미지는 매일 정리

### 5. 다른 사용자의 자료 접근 차단 (IDOR)
- 모든 조회·수정·삭제 쿼리에 토큰에서 꺼낸 `userId`를 조건으로 포함
- 남의 자료는 **403이 아니라 404**로 응답해 존재 여부도 노출하지 않음 → 테스트로 검증

### 6. 비밀번호 찾기
- 재설정 링크의 토큰은 리프레시 토큰처럼 **해시만 저장**, 30분 만료, 쓰는 순간 삭제(동시에 두 번 써도 한 번만 성공)
- 가입하지 않은 이메일도 똑같이 응답해 **가입 여부를 알아낼 수 없게** 하고, 같은 계정은 1분에 한 번만 요청 가능
- 메일은 토큰 저장이 **커밋된 뒤 별도 스레드**에서 발송 → 응답이 늦어지지 않고, 응답 시간으로 가입 여부를 추측할 수도 없음
- 비밀번호를 바꾸면 남은 재설정 링크와 **모든 기기의 리프레시 토큰을 폐기**
- 메일 계정이 없는 서버에서는 "보냈어요"라고 거짓 안내하지 않고 503으로 알림

### 7. 그 밖에
- **리프레시 토큰**: DB에는 SHA-256 해시만 저장, 재발급할 때마다 새 토큰으로 교체(회전)
- **태그 수정**: "전부 지우고 다시 넣기"는 flush 순서 때문에 유니크 제약에 걸릴 수 있어, 빠진 연결만 삭제하고 새 태그만 추가하는 방식으로 변경
- **시간**: `Clock` 빈을 주입해 복습 날짜 계산을 한국 시간 기준으로 고정, 테스트에서는 시계를 바꿔 날짜 경계를 검증. UTC로 도는 컨테이너에서 등록일이 9시간 이르게 저장되던 문제는 JVM 기본 시간대를 맞추고 기존 값을 Flyway(V10)로 보정
- **로그인 실패 제한**: 같은 이메일로 5번 연속 틀리면 15분 동안 맞는 비밀번호도 429로 막음, 없는 이메일도 똑같이 세서 잠금 여부로 가입 여부를 알 수 없게 함
- **검색·페이징**: LIKE 특수문자 이스케이프, 정렬에 `id`를 추가해 같은 시각 자료의 중복·누락 방지

<br>

## 테스트

```bash
./gradlew test
```

- **116개** (서비스 통합 테스트 + MockMvc API 테스트 + 단위 테스트), 테스트 프로필 + H2로 DB 설치 없이 실행
- 소유권(타인 자료 404), 토큰 없음·만료, 로그인 유지 쿠키, 비밀번호 재설정(1회용·만료·가입 여부 숨김), 로그인 실패 잠금(5회·15분), 입력 검증, 태그 합치기, 복습 날짜 계산(시계 고정), SSRF 판정 15가지(내부망·메타데이터 차단, 공개 주소 허용), 링크 보관·깨진 링크 판정, AI 응답 검증(Gemini는 Mock), 이미지 형식 판별·정리
- GitHub Actions에서 푸시·PR마다 자동 실행

<br>

## 배포와 CI/CD

```mermaid
flowchart LR
    push["git push (main)"] --> test["백엔드 테스트"]
    push --> build["프론트 빌드"]
    test --> deploy["EC2 배포<br/>(자가 호스팅 러너)"]
    build --> deploy
    deploy --> health["헬스체크<br/>/api/health = UP"]
```

- **CI**: 푸시·PR마다 GitHub 호스팅 러너에서 테스트와 빌드를 병렬 실행
- **CD**: main 푸시 + CI 통과 시, EC2에 설치한 러너가 최신 코드로 `docker compose up -d --build` 후 헬스체크
- 러너가 GitHub에 먼저 접속하는 방식이라 배포를 위해 SSH 포트를 외부에 열지 않습니다
- 백엔드 이미지는 **멀티 스테이지 빌드**(JDK로 빌드 → JRE에 jar만), 일반 사용자 권한으로 실행

<br>

## 로컬에서 실행하기

### Docker로 전체 실행 (권장)

```bash
# 1. 환경변수 파일 만들기 (DB_PASSWORD, JWT_SECRET(32자 이상) 채우기, 선택: GEMINI_API_KEY, MAIL_USERNAME·MAIL_PASSWORD)
cp .env.example .env

# 2. DB + 백엔드 + 프론트 실행
docker compose up -d --build

# 3. 브라우저에서 http://localhost 접속
```

### 개발 모드로 실행

```bash
# 백엔드 (PostgreSQL 필요, 환경변수 DB_USERNAME, DB_PASSWORD, JWT_SECRET, 선택: GEMINI_API_KEY)
./gradlew bootRun
# → http://localhost:8080, API 문서: http://localhost:8080/swagger-ui.html

# 프론트
cd lexivault_frontend
npm install
npm run dev
# → http://localhost:5173
```

| 프로필 | 용도 | 특징 |
|---|---|---|
| `dev` (기본) | 내 PC 개발 | `ddl-auto: update`, SQL 로그 |
| `prod` | 서버 (Docker) | Flyway 마이그레이션 + `ddl-auto: validate`, Swagger 끔 |
| `test` | 테스트 | H2 인메모리 DB, 외부 요청·정해진 시각 작업 끔 |

<br>

## 프로젝트 구조

```
├── src/main/java/com/archive/knowledgearchive
│   ├── config/        # Security, JWT 필터, 비동기, 시계(Clock), OpenAPI
│   ├── controller/    # REST API
│   ├── service/       # 비즈니스 로직 (소유권, 태그, 검색, 복습, 링크, AI, 파일)
│   ├── repository/    # JPA 리포지토리, JPQL
│   ├── entity/        # JPA 엔티티
│   ├── dto/           # 요청·응답 DTO (record)
│   ├── link/          # 링크 가져오기, SSRF 차단, URL 정규화, 깨진 링크 검사
│   ├── ai/            # Gemini 호출, 응답 검증, 사용량 제한
│   ├── file/          # 이미지 형식 판별, 파일 저장소, 정리 작업
│   ├── mail/          # 비밀번호 재설정 메일 발송
│   └── exception/     # ErrorCode, 전역 예외 처리
├── src/main/resources
│   ├── application*.yml        # 공통 / dev / prod 설정
│   └── db/migration/           # Flyway SQL (V1 ~ V10)
├── lexivault_frontend/         # Vue 3 프론트엔드 (+ Dockerfile, nginx.conf)
├── docs/images/                # README 스크린샷
├── Dockerfile                  # 백엔드 이미지 (멀티 스테이지)
├── docker-compose.yml          # db + backend + frontend, 볼륨(db-data, uploads)
└── .github/workflows/ci-cd.yml # CI/CD
```

<br>

## 앞으로 할 일

- [ ] HTTPS 적용 (도메인 + 인증서)
- [ ] 이미지 저장소를 S3로 전환 (`FileStorage` 구현체 교체), 비공개 자료는 서명 URL
- [ ] CI에서 Docker 이미지 빌드 → 레지스트리 배포 (서버 빌드 부담 제거)
- [ ] 테스트 DB를 Testcontainers(PostgreSQL)로 전환
- [ ] 사용량 제한을 서버 메모리에서 Redis로 (서버 여러 대 대응)
- [ ] 안드로이드 환경 앱 개발
