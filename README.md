# LexiVault

> 공부하며 모은 글과 링크를 저장하고, **태그와 검색으로 다시 찾는** 개인 지식 아카이브

[![CI/CD](https://github.com/hansol090/LexiVault/actions/workflows/ci-cd.yml/badge.svg)](https://github.com/hansol090/LexiVault/actions/workflows/ci-cd.yml)

- **서비스 주소**: http://3.24.223.58 (회원가입 후 바로 사용할 수 있어요)
- **개발 기간**: 2026.10 ~ 2026.11 (1인 개발)
- **역할**: 기획, 백엔드, 프론트엔드, 배포·CI/CD 전부

<br>

## 화면

| 대시보드 (태그 필터·검색) | 자료 등록 (태그 입력) | 자료 상세 |
|:---:|:---:|:---:|
| ![대시보드](docs/images/dashboard.png) | ![자료 등록](docs/images/create.png) | ![자료 상세](docs/images/detail.png) |

<br>

## 주요 기능

- **회원 인증**: 회원가입·로그인, JWT 기반 무상태 인증, 토큰 만료 시 안내 후 로그인 화면으로 이동
- **자료 관리**: 텍스트 자료와 링크 자료 등록·조회·수정·삭제, **내 자료만** 접근 가능
- **태그**: 대소문자·`#`를 무시하고 하나로 정리, 사용자별 태그 재사용, 태그별 자료 수 집계
- **검색·필터**: 제목·본문·URL·태그 이름 통합 검색, 태그·유형(텍스트/링크) 필터, 필터 상태를 URL에 저장(새로고침·뒤로 가기 유지)
- **페이징**: 20개씩 "더 보기", 같은 시각 자료도 중복·누락 없는 정렬
- **API 문서**: Swagger UI (개발 환경)

<br>

## 기술 스택

| 영역 | 기술 |
|---|---|
| Backend | Java 17, Spring Boot 4.1, Spring Security, Spring Data JPA (Hibernate), JWT(jjwt), Flyway |
| Frontend | Vue 3 (Composition API, `<script setup>`), Vue Router, Vite |
| Database | PostgreSQL 16 (테스트: H2) |
| Infra | Docker, Docker Compose, Nginx, AWS EC2 |
| CI/CD | GitHub Actions (GitHub 호스팅 러너 + 자가 호스팅 러너) |
| Docs·Test | springdoc-openapi (Swagger UI), JUnit 5, MockMvc, AssertJ |

<br>

## 아키텍처

```mermaid
flowchart LR
    user["사용자 브라우저"] -->|"HTTP :80"| nginx

    subgraph ec2["AWS EC2 (Docker Compose)"]
        nginx["frontend 컨테이너<br/>Nginx + Vue 빌드 파일"]
        backend["backend 컨테이너<br/>Spring Boot"]
        db[("db 컨테이너<br/>PostgreSQL + 볼륨")]
        runner["GitHub Actions<br/>자가 호스팅 러너"]
        nginx -->|"/api 리버스 프록시"| backend
        backend -->|"JPA / Flyway"| db
        runner -->|"docker compose up --build"| backend
    end

    github["GitHub<br/>push · CI(테스트·빌드)"] -.->|"러너가 작업을 받아 감"| runner
```

- 브라우저는 **Nginx 하나만** 봅니다. 화면과 API가 같은 주소라 CORS 문제가 없고, 백엔드·DB 포트는 외부에 열지 않습니다.
- 보안 그룹은 **HTTP(80)만 공개**, SSH(22)는 관리자 IP로 제한합니다.

<br>

## ERD

```mermaid
erDiagram
    USERS ||--o{ DOCUMENTS : "작성"
    USERS ||--o{ TAGS : "소유"
    DOCUMENTS ||--o{ DOCUMENT_TAGS : "태그 연결"
    TAGS ||--o{ DOCUMENT_TAGS : "자료 연결"

    USERS {
        bigint id PK
        varchar name
        varchar email UK "소문자로 정규화"
        varchar password "BCrypt 해시"
        timestamp created_at
    }
    DOCUMENTS {
        bigint id PK
        bigint user_id FK "NOT NULL"
        varchar title "최대 200자"
        text content
        varchar source_url "링크 자료만"
        timestamp created_at
        timestamp updated_at
    }
    TAGS {
        bigint id PK
        bigint user_id FK
        varchar name "표시용"
        varchar normalized_name "비교용, (user_id, normalized_name) UNIQUE"
        timestamp created_at
    }
    DOCUMENT_TAGS {
        bigint id PK
        bigint document_id FK
        bigint tag_id FK "(document_id, tag_id) UNIQUE"
    }
```

- 문서↔태그 다대다 관계는 `@ManyToMany` 대신 **연결 엔티티(DocumentTag)** 로 풀었습니다. 연결에 컬럼(예: AI가 붙인 태그인지)을 추가할 수 있게 하기 위해서입니다.
- 스키마는 **Flyway**(`src/main/resources/db/migration`)로 버전 관리하고, 가장 많은 조회인 "내 자료 최신순"을 위해 `(user_id, created_at DESC, id DESC)` 인덱스를 둡니다.

<br>

## API

| 메서드 | 경로 | 설명 | 인증 |
|---|---|---|:---:|
| POST | `/api/auth/signup` | 회원가입 | - |
| POST | `/api/auth/login` | 로그인 (JWT 발급) | - |
| GET | `/api/documents?tag=&type=&q=&page=&size=` | 내 자료 목록 (필터·검색·페이징) | ✅ |
| POST | `/api/documents` | 자료 등록 | ✅ |
| GET | `/api/documents/{id}` | 자료 상세 | ✅ |
| PUT | `/api/documents/{id}` | 자료 수정 (`tags` 생략 시 유지, `[]`면 제거) | ✅ |
| DELETE | `/api/documents/{id}` | 자료 삭제 | ✅ |
| GET | `/api/tags` | 내 태그 + 태그별 자료 수 | ✅ |
| GET | `/api/health` | 서버·DB 상태 (200 UP / 503 DOWN) | - |

에러는 모두 같은 형식으로 응답합니다.

```json
{ "status": 400, "code": "INVALID_INPUT", "message": "입력값이 올바르지 않습니다.", "errors": { "title": "제목을 입력해 주세요." } }
```

<br>

## 기술적 고민과 해결

### 1. 목록 조회 N+1 문제: 쿼리 12개 → 3개
- **문제**: 목록에서 각 자료의 태그를 지연 로딩하면서 자료 수만큼 추가 쿼리가 발생 (Hibernate 통계로 측정)
- **선택지**: 컬렉션 fetch join은 페이징과 함께 쓰면 전체를 메모리에 올려 자르는 문제가 있음
- **해결**: `default_batch_fetch_size`로 지연 로딩을 IN 조건으로 묶음 → 자료 수와 관계없이 **3개**. 이후 페이징을 DB에서 그대로 처리할 수 있었음

### 2. 다른 사용자의 자료 접근 차단 (IDOR)
- 모든 조회·수정·삭제 쿼리에 토큰에서 꺼낸 `userId`를 조건으로 포함 (`findByIdAndUser_Id`)
- 남의 자료는 **403이 아니라 404**로 응답해 존재 여부도 노출하지 않음 → 테스트로 검증

### 3. 태그 수정 시 유니크 제약 위반 가능성
- "전부 지우고 다시 넣기"는 Hibernate가 flush 때 **INSERT를 DELETE보다 먼저** 실행해 `(document_id, tag_id)` 유니크 제약에 걸릴 수 있음
- 새 목록과 비교해 **빠진 연결만 삭제, 새 태그만 추가**하는 차이 반영 방식으로 변경

### 4. 검증 에러가 401로 바뀌던 문제
- 처리되지 않은 예외가 `/error`로 재요청될 때 Spring Security 6가 권한 검사를 해서 401로 가려짐
- `@RestControllerAdvice`로 모든 예외를 하나의 JSON 형식으로 처리하고, 필터 단계의 401도 같은 형식으로 직접 응답. 만료 토큰은 `TOKEN_EXPIRED`로 구분

### 5. 그 밖에
- **검색**: PostgreSQL이 null 파라미터 타입을 추론하지 못하는 문제 → "조건 없음"을 빈 문자열로 표현, 사용자가 입력한 `%`, `_`는 LIKE 이스케이프
- **페이징**: 정렬 기준에 `id`를 추가해 같은 시각 자료의 페이지 간 중복·누락 방지, 화면에서 하던 유형 필터를 서버로 이동
- **프론트**: 필터 상태를 URL에 저장, 검색 디바운스(300ms), 늦게 도착한 이전 응답 무시, 한글 조합 중 Enter 처리(`isComposing`)

<br>

## 테스트

```bash
./gradlew test
```

- **24개** (서비스 통합 테스트 + MockMvc API 테스트), 테스트 프로필 + H2로 DB 설치 없이 실행
- 소유권(타인 자료 404), 토큰 없음·만료(401 UNAUTHORIZED / TOKEN_EXPIRED), 입력 검증(400), 중복 가입(409), 태그 정리·차이 반영, 검색·LIKE 이스케이프, 페이징, 헬스체크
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
- 러너가 GitHub에 먼저 접속하는 방식이라 **SSH 포트를 외부에 열지 않습니다**
- 백엔드 이미지는 **멀티 스테이지 빌드**(JDK로 빌드 → JRE에 jar만), 일반 사용자 권한으로 실행
- 비밀값(DB 비밀번호, JWT 키)은 서버의 `.env`로만 주입하고 저장소에 올리지 않습니다

<br>

## 로컬에서 실행하기

### Docker로 전체 실행 (권장)

```bash
# 1. 환경변수 파일 만들기 (DB_PASSWORD, JWT_SECRET(32자 이상) 채우기)
cp .env.example .env

# 2. DB + 백엔드 + 프론트 실행
docker compose up -d --build

# 3. 브라우저에서 http://localhost 접속
```

### 개발 모드로 실행

```bash
# 백엔드 (PostgreSQL 필요, 환경변수 DB_USERNAME, DB_PASSWORD, JWT_SECRET 설정)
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
| `test` | 테스트 | H2 인메모리 DB |

<br>

## 프로젝트 구조

```
├── src/main/java/com/archive/knowledgearchive
│   ├── config/        # Security, JWT 필터, OpenAPI 설정
│   ├── controller/    # REST API
│   ├── service/       # 비즈니스 로직 (소유권, 태그 정리, 검색)
│   ├── repository/    # JPA 리포지토리, JPQL
│   ├── entity/        # User, Document, Tag, DocumentTag
│   ├── dto/           # 요청·응답 DTO (record)
│   └── exception/     # ErrorCode, 전역 예외 처리
├── src/main/resources
│   ├── application*.yml        # 공통 / dev / prod 설정
│   └── db/migration/           # Flyway SQL
├── lexivault_frontend/         # Vue 3 프론트엔드 (+ Dockerfile, nginx.conf)
├── Dockerfile                  # 백엔드 이미지 (멀티 스테이지)
├── docker-compose.yml          # db + backend + frontend
└── .github/workflows/ci-cd.yml # CI/CD
```

<br>

## 앞으로 할 일

- [ ] **AI 요약·태그 추천**: 저장한 글을 AI가 읽고 요약과 태그를 제안 (서버에서 비동기 호출, 사용자가 선택해 적용)
- [ ] HTTPS 적용 (도메인 + 인증서)
- [ ] CI에서 Docker 이미지 빌드 → 레지스트리 배포 (서버 빌드 부담 제거)
- [ ] 테스트 DB를 Testcontainers(PostgreSQL)로 전환
- [ ] 리프레시 토큰
