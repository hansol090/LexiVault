# 백엔드(Spring Boot) 이미지를 만드는 레시피
# 멀티 스테이지 빌드: 1단계에서 jar를 만들고, 2단계에는 실행에 필요한 jar만 가져가서 이미지 크기를 줄임

# ===== 1단계: 빌드 (JDK + Gradle로 jar 만들기) =====
# Java 17 개발 도구(JDK)가 들어 있는 공식 이미지
FROM eclipse-temurin:17-jdk AS build
# 컨테이너 안의 작업 폴더
WORKDIR /app

# Gradle 실행 파일과 설정만 먼저 복사 (소스보다 덜 바뀌므로, 의존성 다운로드 단계를 캐시로 재사용하기 위해)
COPY gradlew .
COPY gradle gradle
COPY build.gradle settings.gradle ./
# 윈도우 줄바꿈(CRLF)이 섞여 있어도 리눅스에서 실행되도록 정리하고 실행 권한 부여
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew
# 의존성만 미리 내려받기 (build.gradle이 바뀌지 않으면 다음 빌드에서 이 단계는 캐시 사용 → 빌드가 빨라짐)
RUN ./gradlew dependencies --no-daemon > /dev/null

# 소스 코드 복사 후 실행용 jar 만들기 (테스트는 CI에서 따로 돌리므로 이미지 빌드에서는 생략)
COPY src src
RUN ./gradlew bootJar --no-daemon -x test

# ===== 2단계: 실행 (JRE + jar만) =====
# Java 17 실행 환경(JRE)만 있는 가벼운 이미지 (컴파일러·Gradle 없음)
FROM eclipse-temurin:17-jre
WORKDIR /app

# 관리자(root)가 아닌 일반 사용자로 실행하기 위한 계정 생성 (컨테이너가 뚫려도 피해를 줄이기 위해)
RUN groupadd --system app && useradd --system --gid app app

# 이미지 업로드 폴더를 만들고 일반 사용자에게 쓰기 권한을 줌 (도커 볼륨이 이 폴더에 연결됨)
RUN mkdir -p /app/uploads && chown app:app /app/uploads

# 1단계에서 만든 jar만 복사
COPY --from=build /app/build/libs/*.jar app.jar

# 이후 명령은 일반 사용자 권한으로 실행
USER app

# 이 컨테이너가 8080 포트를 쓴다는 표시 (문서 역할)
EXPOSE 8080

# 기본 실행 프로필은 운영(prod)
ENV SPRING_PROFILES_ACTIVE=prod

# 컨테이너가 시작될 때 실행할 명령
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
