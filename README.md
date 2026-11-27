<div align="center">

# HaksaPick

**놓치기 쉬운 학교 소식, 나에게 필요한 공지만 한곳에서.**

학교 게시판을 수집하고 관심 조건과 학적 정보를 바탕으로 공지를 탐색·분류하는 AI 개인화 서비스입니다.

![React](https://img.shields.io/badge/React-18-20232A?logo=react&logoColor=61DAFB)
![TypeScript](https://img.shields.io/badge/TypeScript-5.7-3178C6?logo=typescript&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?logo=springboot&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-Python_3.11-009688?logo=fastapi&logoColor=white)
![Supabase](https://img.shields.io/badge/Supabase-PostgreSQL-3ECF8E?logo=supabase&logoColor=white)

[주요 기능](#주요-기능) · [이용 흐름](#이용-흐름) · [아키텍처](#시스템-아키텍처) · [실행 방법](#실행-방법)

</div>

## 주요 기능

| AI 채팅 | 맞춤 공지 | 알림·피드백 |
| --- | --- | --- |
| 자연어로 공지를 찾고 관심 조건을 설정합니다. | 관심 조건, 학적 정보, 원문 근거를 바탕으로 공지를 분류합니다. | 추천 알림을 확인하고 공지에 대한 피드백을 남깁니다. |
| 학적 정보 수정 · 변경안 검토 · 명시적 승인 | 추천 · 확인 필요 · 자격 미충족 · 마감 | 알림 읽음 · 원문 이동 · 도움돼요 / 관련 없어요 |

## 이용 흐름

```mermaid
flowchart LR
    A["서비스 진입"] --> B["학적 정보 입력<br/>또는 건너뛰기"]
    B --> C["AI 채팅"]
    C --> D["관심 조건 변경안"]
    D --> E{"사용자 확인"}
    E -->|수정| C
    E -->|승인| F["관심 조건 저장"]
    F --> G["개인 맞춤 공지"]
    G --> H["원문 확인 · 피드백"]
```

AI가 제안한 관심 조건은 사용자 승인 전까지 확정되지 않습니다. 확인할 수 없는 지원 자격이나 마감일은 임의로 추정하지 않습니다.

## 시스템 아키텍처

```mermaid
flowchart TB
    U["사용자"] --> FE["Frontend<br/>React · TypeScript"]
    FE -->|"공통 인증 · REST / SSE"| BE["Backend<br/>Spring Boot"]
    subgraph SUP["Supabase · PostgreSQL"]
        ADB["A · 수집 공지"]
        BDB["B · 학적 정보 · 관심 조건 · 추천"]
        CDB["C · 알림 · 피드백"]
    end
    A["A · 공지 수집기"] --> ADB
    A -.->|"저장 완료 이벤트"| BE
    BE -->|"읽기"| ADB
    BE <-->|"저장 · 조회"| BDB
    BE <-->|"저장 · 조회"| CDB
    BE <-->|"서버 내부 API"| CORE["Core<br/>FastAPI · LangChain · LangGraph"]
    CORE <-->|"구조화 판단"| LLM["Claude Haiku"]
```

### 추천 처리

```mermaid
flowchart LR
    N["학교 공지"] --> R["메타데이터 · 관련어 · BM25"]
    R --> M["원문 공통 분석"]
    M --> P["개인화 관련성 · 지원 자격"]
    P --> V["근거 검증 · 정책 분류"]
    V --> S["추천 기록 저장"]
    S --> UI["맞춤 공지"]
    S -->|"알림 가능한 추천만"| T["알림"]
```

## 저장소 구조

```text
frontend/   React 서비스 화면
backend/    Spring Boot API, 사용자별 설정, 추천 큐, 알림 및 피드백
core/       FastAPI 기반 대화·검색·추천 엔진
```

## 실행 방법

### 요구 환경

Java 17, Node.js 22, Python 3.11, Poetry. 실제 공지와 추천 기록은 PostgreSQL(Supabase)에 저장됩니다. 개발 환경에서는 기존 C의 개발용 게스트 인증과 H2를 사용할 수 있습니다.

### 1. Core

```powershell
cd core
poetry install
$env:HAKSAPICK_PAID_ENABLED = "0"
$env:HAKSAPICK_RECOMMENDATION_ENABLED = "0"
# HAKSAPICK_CORE_INTERNAL_TOKEN은 안전한 환경변수로 별도 설정
poetry run uvicorn app.main:app --host 127.0.0.1 --port 8000
```

### 2. Backend

별도 터미널에서 실행합니다. 로컬 H2 모드는 실제 공지 추천 결과를 제공하지 않습니다.

```powershell
cd backend
$env:B_CORE_URL = "http://127.0.0.1:8000/internal/haksapick/interpret"
$env:B_CORE_RANK_URL = "http://127.0.0.1:8000/internal/haksapick/rank"
$env:B_CORE_RECOMMEND_URL = "http://127.0.0.1:8000/internal/haksapick/recommend"
$env:B_RECOMMENDATION_WORKER_ENABLED = "false"
# Core와 동일한 HAKSAPICK_CORE_INTERNAL_TOKEN을 설정
.\gradlew.bat bootRun --args='--spring.profiles.active=dev --server.address=127.0.0.1'
```

실제 공유 DB에 연결하려면 `CAMPUS_DB_URL`, `CAMPUS_DB_USER`, `CAMPUS_DB_PASSWORD`를 서버 환경변수로 설정하고 `dev,supabase` 프로필을 사용합니다. 기존 A·B 테이블을 유지하며 C 테이블이 없다면 관리자가 [C 스키마](backend/db/provision-c.sql)를 적용합니다. 비개발 환경에서는 플랫폼 JWT·공통 응답 어댑터·호스트 인증 공급자가 필요합니다.

### 3. Frontend

```powershell
cd frontend
npm ci
npm run dev
```

Vite는 `/api` 요청을 Backend로 전달합니다. Frontend에서 Core나 Claude를 직접 호출하지 않습니다.

### 운영 설정

| 환경변수 | 용도 |
| --- | --- |
| `CAMPUS_DB_URL`, `CAMPUS_DB_USER`, `CAMPUS_DB_PASSWORD` | 공통 서버 DB 접속 |
| `CAMPUS_JWT_ISSUER_URI`, `CAMPUS_JWT_JWK_SET_URI`, `CAMPUS_JWT_AUDIENCE` | C의 플랫폼 인증 검증 |
| `HAKSAPICK_CORE_INTERNAL_TOKEN` | Backend–Core 내부 인증 |
| `ANTHROPIC_API_KEY` | Core 전용 Claude API 키 |
| `HAKSAPICK_PAID_ENABLED` | 유료 AI 호출 허용 (기본 꺼짐) |
| `HAKSAPICK_RECOMMENDATION_ENABLED`, `B_RECOMMENDATION_WORKER_ENABLED` | 자동 추천 실행 (기본 꺼짐) |
| `HAKSAPICK_DAILY_MAX_CALLS`, `HAKSAPICK_DAILY_BUDGET_USD` | 단일 Core 프로세스의 KST 일일 호출·비용 한도 |
| `B_RECOMMENDATION_DAILY_LIMIT` | Backend의 DB 기반 일일 추천 평가 횟수 제한 |

실제 API 키와 DB 비밀번호는 저장소에 포함하지 않습니다. 유료 호출은 검증 범위와 예산을 확정한 후에만 활성화합니다. Core의 일일 예산은 단일 프로세스 메모리 기준이므로 재시작·다중 인스턴스를 포함하는 결제 한도는 별도로 관리해야 합니다.

### 수집기 연동

A 수집기가 신규·수정 공지를 저장한 뒤 다음 API에 변경된 공지 ID를 전달합니다.

```http
POST /api/tools/haksapick/internal/recommendations/notices-changed
Authorization: Bearer <서비스 토큰: recommendation:enqueue 권한>
Content-Type: application/json

{"notice_ids":[3683,3738]}
```

최대 100개의 중복 없는 양의 ID를 전달합니다. HTTP 202는 대기열 등록을 의미하며 분석 완료가 아닙니다. 실제 수집기 호출 연결과 운영 토큰 발급은 A·플랫폼 연동 단계에서 확인합니다.

## 테스트

```powershell
# 각 디렉터리에서 실행
# backend
.\gradlew.bat test
# core
poetry run pytest -q
# frontend
npm run lint
npm test
npm run build
```

공유 DB 검증은 별도의 opt-in 롤백 테스트를 사용합니다. 통합 검증에서는 실제 유료 AI 호출을 기본 차단합니다.

## 개발 저장소

| 영역 | 저장소 |
| --- | --- |
| A · 공지 수집 | [Database-Crawler](https://github.com/HaksaPick/Database-Crawler) |
| B · 대화형 개인화 및 추천 | [haksapick-chat](https://github.com/HaksaPick/haksapick-chat) |
| C · 공지·알림 연동 | [C API 및 연동 문서](https://github.com/HaksaPick/HaksaPick-Production/tree/docs/c) |

상세 설계, 개발 과정, 평가 자료는 각 개발 저장소에서 관리합니다. 이 저장소에는 서비스 실행 코드와 기능 검증 코드만 유지합니다.
