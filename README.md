<div align="center">

# HaksaPick

**놓치기 쉬운 학교 소식, 나에게 필요한 공지만 한곳에서.**

학교 공지 수집 데이터에서 필요한 소식을 찾고, 관심 조건과 학적 정보를 바탕으로 맞춤 추천·알림을 제공하는 서비스입니다.

![React](https://img.shields.io/badge/React-18-20232A?logo=react&logoColor=61DAFB)
![TypeScript](https://img.shields.io/badge/TypeScript-5.7-3178C6?logo=typescript&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3-6DB33F?logo=springboot&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-Python_3.11-009688?logo=fastapi&logoColor=white)
![Supabase](https://img.shields.io/badge/Supabase-PostgreSQL-3ECF8E?logo=supabase&logoColor=white)

[주요 기능](#주요-기능) · [이용 흐름](#이용-흐름) · [아키텍처](#시스템-아키텍처) · [실행 방법](#실행-방법) · [플랫폼 연동](#플랫폼-연동) · [검증 상태](#검증-상태)

</div>

## 현재 통합 범위

A(수집기)는 별도 저장소에서 운영하며 공용 Supabase에 공지를 저장합니다. 이 저장소는 B(대화·개인화·추천)와 C(맞춤 공지·알림·피드백)의 실행 코드를 하나의 Backend와 Frontend로 통합합니다. A의 수집 완료 이벤트 수신 API는 구현되어 있으나 실제 수집기 호출 연결은 남아 있습니다.

| 영역 | 역할 |
| --- | --- |
| A | 공지 수집 및 원문·버전 저장 |
| B | 관심 조건·학적 정보, AI 대화, 검색, 개인화 평가·추천 작업 |
| C | 추천 목록·분류·전체 개수, 알림·읽음·피드백 및 화면 갱신 |

## 주요 기능

### 1. 대화형 공지 탐색

| 기능 | 설명 |
| --- | --- |
| 자연어 검색 | 원하는 학교 소식을 문장으로 요청하면 실제 수집 공지를 검색합니다. |
| 다중 턴 검색 | 직전 검색 결과에서 지역·지원 대상 등을 기준으로 다시 좁히거나 특정 공지의 상세 내용을 확인합니다. |
| 게시판·게시일 필터 | 게시 부서 및 기간을 지정해 검색합니다. |
| 원문 근거 및 링크 | 제목·게시일·출처와 원문 일부를 표시하고, 지원 자격·신청 방법·기간을 확인할 수 있도록 돕습니다. 유사한 재게시 공지는 가능한 범위에서 묶습니다. |
| 일회성·지속 수신 구분 | 이번에만 검색하거나, 관심 있는 소식을 앞으로도 받아보기 위한 변경안을 검토할 수 있습니다. |

### 2. 개인화 설정

| 기능 | 설명 |
| --- | --- |
| 학적 정보 | 학과·학년·학적 상태·취득 학점·직전 학기 평점 및 만점을 선택적으로 입력·수정합니다. |
| 자연어 관심 조건 | 대화를 통해 관심 주제와 포함·제외 조건을 추가·수정·삭제합니다. |
| 조건 중요도 | 꼭 알려주기·우선 추천·추천 제외·가급적 제외를 구분합니다. |
| 변경안 검토 및 승인 | 제안된 조건을 검토·수정·취소하며 명시적 승인 후에만 확정 설정으로 저장합니다. |
| 대화 상태 유지 | 동일 사용자·브라우저 탭에서 메뉴 이동 및 새로고침 후 대화를 복원하고, 새 대화를 시작할 수 있습니다. 유효한 미승인 변경안은 서버 확인 후 복원합니다. |

### 3. 개인 맞춤 공지

| 기능 | 설명 |
| --- | --- |
| 개인화 평가 | 공지 원문과 저장된 관심 조건·학적 정보를 비교하여 관련성, 지원 자격, 마감 상태를 판단합니다. |
| 추천 분류 | 추천·확인 필요·자격 미충족을 구분하고 마감된 공지를 별도로 표시할 수 있습니다. |
| 추천 이유·확인 사항 | 개인화 판단 근거와 추가 확인이 필요한 내용을 표시합니다. 원문만으로 확정할 수 없는 지원 자격은 단정하지 않습니다. |
| 현재 추천·이력 | 저장된 현재 추천, 과거 추천 이력 및 특정 공지의 추천 판단 기록을 채팅에서 조회할 수 있습니다. |
| 목록 조회·갱신 | 맞춤 공지의 전체 개수와 페이지 단위 목록을 조회하고, 추천 계산 요청과 결과 조회를 구분합니다. |

### 4. 알림 및 피드백

| 기능 | 설명 |
| --- | --- |
| 추천 알림 | 알림 정책을 충족하는 추천 공지에 사이트 내부 알림을 생성하며, 동일 사용자·공지·버전의 중복 알림을 방지합니다. |
| 알림 확인 | 전체·미확인 알림 조회, 미확인 개수, 개별 및 공지별 읽음 처리를 지원합니다. |
| 실시간 갱신 | 추천·알림 변경 신호를 SSE로 전달하고 화면에서 최신 목록을 다시 조회합니다. |
| 원문 이동·피드백 | 공지 원문을 열고 도움돼요·관련 없어요 피드백을 저장하거나 취소합니다. 피드백만으로 관심 조건을 자동 변경하지 않습니다. |

> 위 기능은 통합 코드의 제공 범위입니다. 자동 추천 Worker와 유료 호출은 기본 비활성화되어 있으며 A 수집 완료 이벤트의 실제 호출 연결, 운영 알림/SSE, 플랫폼 인증 및 외부 접속은 별도 운영 검증이 필요합니다. 검증 상태는 [아래 표](#검증-상태)를 참고하세요.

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

AI가 제안한 관심 조건은 사용자 승인 전까지 확정되지 않습니다. 일회성 검색은 저장된 조건을 변경하지 않으며, 확인되지 않은 지원 자격은 확인 필요로 표시합니다.

채팅은 같은 사용자·브라우저 탭에서 최대 80개 메시지를 유지합니다. 새로고침 후 완료된 대화와 유효한 변경안을 복원하되 미완료 유료 요청을 자동 재전송하지 않습니다. 새 대화 또는 사용자 전환 시 채팅 상태를 정리합니다. 장기 대화 기록이나 기기 간 대화 동기화는 제공하지 않습니다.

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
run_host.py 관리자 PC에서 통합 실행·검증·빌드
.env.host.example  로컬 통합 환경 설정 템플릿
```

## 실행 방법

### 관리자 설정 및 실제 공유 Supabase 통합 실행

Java 17, Node.js 22.x, Python 3.11, Poetry가 필요합니다. Gradle은 저장소의 Wrapper를 사용합니다.

최초 설치는 저장소 루트에서 진행합니다.

```powershell
cd core
poetry env use 3.11
poetry install
cd ../frontend
npm ci
cd ..
```

Linux/macOS에서도 동일한 설치 명령을 사용할 수 있습니다. 운영 배포용 빌드만 필요한 경우 Core 의존성과 비밀 설정은 빌드에 필요하지 않습니다.

저장소 루트에서 `.env.host.example`을 `.env.host`로 복사하고 관리자만 DB 접속 정보와 Claude API 키를 등록합니다. 이 파일은 Git에서 제외되며 브라우저나 다른 사용자의 PC에 배포하지 않습니다. 기존 B 환경변수도 재사용 가능하며 없는 비밀 값은 숨김 입력을 사용합니다.

```powershell
# 관리자 환경 설정 파일 생성 (최초 한 번)
Copy-Item .env.host.example .env.host
notepad .env.host

# 실제 Supabase A/B/C read/write/rollback (유료 호출 없음)
python run_host.py --smoke-only

# 실제 Claude 제안·승인·검색·추천·사용자 분리 (유료, 전용 test owner / rollback)
python run_host.py --paid-smoke

# 실제 공유 DB 및 Claude 채팅을 사용하는 빌드된 로컬 UI
python run_host.py --paid-chat

# 플랫폼에 배포할 기본 Frontend dist 및 Backend JAR (DB/키 불필요)
python run_host.py --build-only
```

| 명령 | 실행 범위 |
| --- | --- |
| `python run_host.py` | 실제 DB + 빌드된 로컬 UI, 유료 AI 호출 OFF |
| `--smoke-only` | 실제 공유 DB 롤백 테스트만 실행 |
| `--paid-smoke` | 실제 Claude와 공유 DB 통합 테스트, 테스트 사용자 데이터 롤백 |
| `--paid-chat` | 실제 공유 DB + Claude 채팅, 자동 추천 Worker OFF |
| `--build-only` | 배포용 Backend JAR 및 Frontend dist 생성, DB/키 불필요 |

유료 모드에서는 호출 횟수와 일일 비용 한도를 설정합니다. 관리자 설정 파일에 값이 없으면 터미널에서 입력합니다. 서버를 실행한 터미널에서 Ctrl+C를 누르면 해당 실행에서 시작한 프로세스를 종료합니다.

기본 `python run_host.py`는 유료 호출 없이 실행합니다. Windows와 Linux에서 동일한 환경 변수와 실행 명령을 사용하며 필요한 서비스 포트는 .env.host에서 바꿀 수 있습니다. 기존 PowerShell 스크립트는 개발 서버 기반의 호환 실행 경로입니다.

UI 실행 모드에서는 공유 DB 롤백 테스트가 통과하고 skip되지 않았는지 확인한 뒤 JAR와 별도 `frontend/dist-local` 빌드를 생성합니다. 세 프로세스와 HTTP 응답을 확인하며 로그는 `.runtime/*.log`에 기록됩니다. Ctrl+C로 이 실행에서 시작한 프로세스를 종료합니다. 기본 주소 http://127.0.0.1:5175/tools/haksapick/. `dist-local`은 명시적인 loopback 검증 전용이며 공개 배포할 수 없습니다. 기본 production `dist`는 기존 플랫폼 인증/응답 계약을 요구합니다.

로컬 통합 실행은 `dev,supabase` 및 기존 개발용 게스트 인증이며 실제 공유 DB에 저장됩니다. 자동 추천 Worker는 다른 사용자의 공유 대기열까지 처리하지 않도록 꺼 둡니다. 유료 smoke는 실제 Core와 한 공지를 사용하며 알림은 실제 정책이 허용하는 경우에만 확인합니다. 이는 공유 Worker의 실제 비동기/after-commit 동작이나 플랫폼 인증 테스트를 대체하지 않습니다.

DB는 기존 `haksapick_b` 제한 계정으로 Supabase direct 또는 session pooler(5432)에 TLS로 접속합니다. H2는 자동 회귀 테스트 또는 명시적인 `dev` 로컬 실험에만 사용하며 배포 통합 검증 결과로 인정하지 않습니다.

### 개발 환경과 실제 배포의 차이

| 구분 | DB / 인증 | 용도 |
| --- | --- | --- |
| `dev` | H2 / 개발 게스트 JWT | 단독 개발·자동 회귀 |
| `dev,supabase` | 실제 PostgreSQL / 개발 게스트 JWT | 관리자 PC의 loopback 통합 검증 |
| `production,supabase` | 실제 PostgreSQL / 플랫폼 JWT | 실제 사용자 서비스 배포 |

현재 로컬 실행은 다른 사용자의 PC에서 접속하는 공개 서버가 아닙니다. 별도 서버로 이전할 때는 배포용 JAR·dist·Core 환경과 비용 장부를 준비하고 아래 플랫폼 계약을 연결합니다. Docker나 특정 클라우드에 의존하지 않습니다.

### 실제 배포 환경

Backend는 `production,supabase` 프로필로 실행하며 실제 JDBC URL과 플랫폼 JWT issuer/JWK/audience를 주입합니다. `dev` 프로필과 개발용 게스트 인증은 운영에 포함하지 않습니다. DB 스키마는 validate-only이며 기존 A/B/C 테이블을 초기화하지 않습니다. C 테이블이 없는 신규 환경에서만 관리자가 [C 스키마](backend/db/provision-c.sql)를 적용합니다.

Core는 Backend에서만 접근할 수 있는 서버에 배포하고 동일한 내부 토큰을 주입합니다. Claude API 키는 Core에만 주입합니다. Frontend는 `npm ci && npm run build`로 생성된 dist를 플랫폼의 /tools/haksapick/에 배포하고, /api 프록시·호스트 tokenProvider·subscribeAuthChange·CommonResponse 어댑터를 실제 플랫폼에서 제공해야 합니다. 실제 배포 호스트와 플랫폼 인증/응답 규격, A 수집기 서비스 토큰 및 이벤트 호출 확인은 필수입니다. 운영 추천 Worker 및 유료 호출은 검증된 예산과 큐 운영 범위에 따라 명시적으로 활성화합니다.

## 플랫폼 연동

API basePath는 `/api/tools/haksapick`, 화면 경로는 `/tools/haksapick/`입니다. Frontend는 Backend에만 접근하며 Supabase와 Core를 직접 호출하지 않습니다.

### 인증과 공통 응답

- 사용자 API는 서명·issuer·audience·만료가 검증된 JWT의 `sub`로 소유자를 구분합니다. A의 숫자 사용자 ID를 별도로 매핑하지 않습니다.
- 개발 게스트는 dev에서만 발급합니다. HttpOnly 쿠키는 기존 게스트를 다시 찾는 연결 자격증명이며 일반 API 인증 수단이 아닙니다. 일반 API 및 SSE는 Bearer 헤더를 사용합니다. 개발 토큰 기본 유효기간은 600초이며 게스트 연결은 30일입니다.
- 운영에서는 플랫폼 JWT 공급과 지정 CommonResponse의 실제 Backend 구현(`ApiResponseAdapter.success/error`) 및 Frontend 해석 어댑터가 필요합니다. dev의 임시 응답 형식을 최종 플랫폼 규격으로 사용하지 않습니다.
- 호스트는 인증 공급 상태를 먼저 변경하고 로그아웃·계정 전환을 즉시 통지해야 합니다. 인증 토큰을 `localStorage`, URL 또는 `VITE_` 환경변수에 넣지 않습니다.

Frontend main 실행 전에 연결할 호스트 인터페이스는 다음과 같습니다. 실제 SDK 구현이 아니라 연결 위치를 나타내는 템플릿입니다.

```typescript
window.haksapickHost = {
  tokenProvider: async ({ forceRefresh }) => {
    // 플랫폼 토큰 발급/갱신 기능에 연결
    throw new Error('플랫폼 토큰 공급자를 연결해야 합니다.');
  },
  subscribeAuthChange(listener: () => void): () => void {
    // 플랫폼 로그아웃·계정 전환 구독 및 해제 함수 반환
    throw new Error('플랫폼 사용자 변경 구독을 연결해야 합니다.');
  },
  responseAdapter: {
    unwrap(body: unknown): unknown {
      // 실제 CommonResponse에서 성공 데이터 추출
      throw new Error('지정 응답 규격을 연결해야 합니다.');
    },
    error(body: unknown, fallback: string): Error {
      return new Error(fallback);
    },
  },
};
```

### 주요 API

모든 상대 경로는 `/api/tools/haksapick` 아래에 있습니다.

| 방식 | 경로 | 역할 |
| --- | --- | --- |
| GET / POST | `/preferences` (GET), `/preferences/profile` (POST) | 설정 조회·학적 정보 저장 |
| POST | `/chat` | 대화·검색·변경안 제안 |
| GET | `/proposals/{proposalId}` | 유효한 본인 변경안 재조회 |
| POST | `/proposals/{proposalId}/approve`, `/cancel` (동일 ID 아래) | 명시적 승인·취소 |
| GET | `/me/notices` | 맞춤 공지·전체 개수·페이지 |
| POST | `/me/notices/refresh` | 추천 작업 등록(202) |
| PUT / DELETE | `/me/notices/{noticeId}/feedback` | 피드백 저장·취소 |
| GET | `/me/notifications`, `/me/notifications/unread-count` | 알림·미확인 개수 |
| PATCH | `/me/notifications/{notificationId}/read`, `/me/notifications/by-notice/read` | 읽음 처리 |
| GET | `/me/notifications/events` | Bearer 기반 SSE |
| POST | `/internal/recommendations/notices-changed` | A 수집 완료 이벤트(`recommendation:enqueue`) |
| POST | `/internal/recommendations/notifications` | 외부 알림 전달(`notice:notify`) |

### C의 기존 계약 유지

맞춤 공지는 C의 `RecommendationSource`에 B 구현을 연결합니다. 기존 예시 추천 대신 사용자별 실제 결과를 조회하며, 분류와 전체 개수 및 ID 기반 조회를 전달합니다. 추천 요청 등록과 결과 조회를 구분하여 화면 이동·SSE 재연결 자체가 유료 분석을 반복 실행하지 않도록 합니다.

알림 중복 기준은 사용자·공지·공지 버전입니다. B는 같은 서버의 알림 서비스를 사용하며 DB 커밋 후 SSE로 변경을 통지합니다. SSE는 `text/event-stream`으로 반환하며 JSON 응답 외피로 감싸지 않습니다. 피드백은 사용자·공지별 저장 및 취소를 지원하고 자동으로 관심 조건을 변경하지 않습니다. 단일 서버의 SSE 연결을 사용하며 다중 서버 중계는 별도 검토 사항입니다.

### 운영 설정

| 환경변수 | 용도 |
| --- | --- |
| `CAMPUS_DB_URL`, `CAMPUS_DB_USER`, `CAMPUS_DB_PASSWORD` | 공통 서버 DB 접속 |
| `CAMPUS_JWT_ISSUER_URI`, `CAMPUS_JWT_JWK_SET_URI`, `CAMPUS_JWT_AUDIENCE` | C의 플랫폼 인증 검증 |
| `B_CORE_URL`, `B_CORE_RANK_URL`, `B_CORE_RECOMMEND_URL` | Backend → Core 내부 interpret/rank/recommend 전체 URL |
| `HAKSAPICK_CORE_INTERNAL_TOKEN` | Backend–Core 내부 인증 |
| `CAMPUS_BACKEND_URL` | Vite 개발·미리보기 API 프록시 대상(운영 Gateway 설정과 구분) |
| `CAMPUS_DB_POOL_MAX`, `CAMPUS_DB_POOL_MIN` | Supabase 연결 풀 최대/최소(기본 4/1) |
| `ANTHROPIC_API_KEY` | Core 전용 Claude API 키 |
| `HAKSAPICK_PAID_ENABLED` | 유료 AI 호출 허용 (기본 꺼짐) |
| `HAKSAPICK_RECOMMENDATION_ENABLED`, `B_RECOMMENDATION_WORKER_ENABLED` | 자동 추천 실행 (기본 꺼짐) |
| `HAKSAPICK_DAILY_MAX_CALLS`, `HAKSAPICK_DAILY_BUDGET_USD` | KST 일일 호출·비용 한도 |
| `HAKSAPICK_BUDGET_LEDGER_PATH` | Core의 영속 일일 비용 카운터 경로 (운영 시 필수 권장) |
| `B_RECOMMENDATION_DAILY_LIMIT` | Backend의 DB 기반 일일 추천 평가 횟수 제한 |

실제 API 키와 DB 비밀번호는 저장소에 포함하지 않습니다. 유료 호출은 검증 범위와 예산을 확정한 후에만 활성화합니다. 로컬 실행기는 기본 `.runtime/ai-budget.sqlite3`에 일일 비용 장부를 저장합니다. 운영에서도 `HAKSAPICK_BUDGET_LEDGER_PATH`를 영속 경로에 지정해야 단일 호스트의 일일 호출·예약 비용이 재시작 후에도 유지됩니다. 이 파일은 서비스 데이터베이스가 아니라 비용 카운터만 저장합니다. 서버 이전 시 파일도 이전해야 하며 다중 호스트 통합 결제 한도는 별도로 관리해야 합니다. 호출당 최대 비용 예약액은 일반 채팅 $0.40512, 추천 최대 출력 기준 $0.44096입니다. 실제 결제 한도는 공급자에서도 설정해야 합니다. 비용 장부 로그의 `settled_micro_usd`는 검증된 토큰 사용량에 대한 보수적 정산액, `unresolved_micro_usd`는 미확인·진행 중 예약액(구버전 장부의 이전 합계 포함)입니다. 기존 일일 사용량을 삭제하거나 임의로 환불하지 않습니다. 입력 토큰의 확실한 상한을 보장할 수 없어 호출당 최악의 예약액은 유지합니다.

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
npm run typecheck
npm run lint
npm test
npm run build
```

공유 DB 검증은 별도의 opt-in 롤백 테스트를 사용합니다. 통합 검증에서는 실제 유료 AI 호출을 기본 차단합니다.

## 검증 상태

| 검증 범위 | 결과 |
| --- | --- |
| 통합 기능 CI (3ee5ab6) | Frontend·Backend·Core·Windows/Linux 실행기·통합 범위 검사 6/6 성공 ([실행 결과](https://github.com/HaksaPick/HaksaPick-Production/actions/runs/46024705937)) |
| 실제 Supabase 공유 DB | 제한 계정 연결 및 테스트 사용자 롤백 성공 (이전 통합 실행) |
| 실제 Claude 통합 | 제안·승인·검색·추천 평가·테스트 사용자 분리 및 롤백 성공 (이전 유료 smoke) |
| 브라우저 QA Round 02 | 24개 중 통과 14 / 부분 통과 9 / 판정 대기 1; 이후 수정 반영, 사용자 요청에 따라 추가 수동 회귀 생략 |
| 공유 추천 Worker·C 알림/SSE·A 실제 이벤트 | 운영 환경에서 추가 검증 필요 |
| 플랫폼 JWT·CommonResponse·외부 사용자 접속 | 실제 플랫폼 연결 및 배포 검증 필요 |

위 성공 기록은 각 검증 시점의 코드에 대한 결과이며 최신 코드의 모든 실제 운영 흐름을 보장하지 않습니다. QA 화면 및 상세 기록은 [B 개발 저장소](https://github.com/HaksaPick/haksapick-chat/tree/main/docs/evidence/production-qa)에만 관리합니다.

## 개발 저장소

| 영역 | 저장소 |
| --- | --- |
| A · 공지 수집 | [Database-Crawler](https://github.com/HaksaPick/Database-Crawler) |
| B · 대화형 개인화 및 추천 | [haksapick-chat](https://github.com/HaksaPick/haksapick-chat) |
| C · 공지·알림 연동 | [C 기존 API 및 연동 문서](https://github.com/HaksaPick/HaksaPick-Production/tree/docs/c) (통합 전 계약 참고; 현재 구현과 다른 예시·미연동 설명은 본 README 및 실행 코드 우선) |

상세 설계, 개발 과정, 평가 자료는 각 개발 저장소에서 관리합니다. 이 저장소에는 서비스 실행 코드와 기능 검증 코드만 유지합니다.


### 검색 및 추천의 제한 사항

- 채팅 기록은 인증된 사용자별 브라우저 탭의 sessionStorage에 최대 80개 메시지만 저장합니다. 새로고침 후 완료된 대화를 복원하되 미완료 유료 요청은 자동 재전송하지 않습니다. 새 대화 및 사용자 전환에서 정리합니다. 미승인 변경안은 기존 ID로 Backend에서 소유권, 버전, 유효기간을 다시 확인한 뒤에만 승인할 수 있습니다. 서버 장기 채팅 기록 저장 및 다른 기기 간 동기화는 제공하지 않습니다.
- 검색의 site_name은 활성 수집 게시판의 이름에 대한 별도 필터이고, 본문 키워드와 다릅니다. 검색 결과는 원문 후보이며 최종 지원 가능 여부를 보장하지 않습니다. 일부 명시적인 학년·재학·단일 학과 요건을 비교하며 복합 조건과 첨부파일은 확인이 필요합니다. 컴퓨터융합학부·인공지능학과·컴퓨터인공지능학부는 출처 검색 별칭으로 처리하되 관련 사업단은 독립 출처로 유지합니다. 별칭은 개인의 지원 자격을 동일하게 확정하는 규칙이 아닙니다.
- 검색 결과의 중복 통합은 화면 표현만 바꾸며 원본 공지 ID, 버전, 추천 저장 키 및 알림 정책은 변경하지 않습니다.
- 변경안 승인, 일회성 검색, 공지 상세 조회, 사용자 분리 및 요청 제한은 실제 브라우저에서 추가 검증해야 합니다. 자동 회귀 테스트만으로 실제 Supabase 검색 정밀도나 Claude 의도 해석의 완전성을 보장하지 않습니다.
