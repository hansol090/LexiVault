# 프론트엔드(Vue) 이미지를 만드는 레시피
# 1단계에서 Vue를 정적 파일(HTML·JS·CSS)로 빌드하고, 2단계에서 Nginx 웹 서버가 그 파일을 전달

# ===== 1단계: 빌드 (Node.js로 vite build) =====
# package.json의 engines 조건(node 22.18 이상)에 맞는 Node 22 이미지
FROM node:22-slim AS build
WORKDIR /app

# 의존성 목록만 먼저 복사해서 설치 (package*.json이 안 바뀌면 다음 빌드에서 캐시 사용)
COPY package.json package-lock.json ./
# package-lock.json에 적힌 버전 그대로 설치 (npm install보다 결과가 항상 같음)
RUN npm ci

# 소스 복사
COPY . .

# API 기본 주소: 같은 주소의 /api 로 요청 → Nginx가 백엔드로 넘겨줌 (빌드 시점에 코드에 들어감)
ARG VITE_API_BASE_URL=/api
ENV VITE_API_BASE_URL=${VITE_API_BASE_URL}

# 배포용 정적 파일 생성 → /app/dist
RUN npm run build

# ===== 2단계: 실행 (Nginx) =====
# 가벼운 Nginx 웹 서버 이미지
FROM nginx:1.27-alpine

# 우리가 만든 Nginx 설정으로 교체 (정적 파일 전달 + /api 요청을 백엔드로 전달)
COPY nginx.conf /etc/nginx/conf.d/default.conf

# 1단계에서 만든 정적 파일만 복사
COPY --from=build /app/dist /usr/share/nginx/html

# 80 포트(HTTP) 사용
EXPOSE 80
