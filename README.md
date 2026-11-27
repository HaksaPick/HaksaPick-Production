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

### 관리자 설정 및 실제 공유 Supabase 통합 실행

Java 17, Node.js 22, Python 3.11, Poetry가 필요합니다. 처음 한 번만 `cd core; poetry install`, `cd ../frontend; npm ci`를 실행합니다.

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

기본 `python run_host.py`는 유료 호출 없이 실행합니다. Windows와 Linux에서 동일한 환경 변수와 실행 명령을 사용하며 필요한 서비스 포트는 .env.host에서 바꿀 수 있습니다. 기존 PowerShell 스크립트는 개발 서버 기반의 호환 실행 경로입니다.

실행 시 공유 DB 테스트가 실제 통과하고 skip되지 않았는지 확인한 뒤 JAR와 별도 `frontend/dist-local` 빌드를 생성합니다. 세 프로세스와 HTTP 응답을 확인하며 로그는 `.runtime/*.log`에 기록됩니다. Ctrl+C로 이 실행에서 시작한 프로세스를 종료합니다. 기본 주소 http://127.0.0.1:5175/tools/haksapick/. `dist-local`은 명시적인 loopback 검증 전용이며 공개 배포할 수 없습니다. 기본 production `dist`는 기존 플랫폼 인증/응답 계약을 요구합니다.

로컬 통합 실행은 `dev,supabase` 및 기존 개발용 게스트 인증이며 실제 공유 DB에 저장됩니다. 자동 추천 Worker는 다른 사용자의 공유 대기열까지 처리하지 않도록 꺼 둡니다. 유료 smoke는 실제 Core와 한 공지를 사용하며 알림은 실제 정책이 허용하는 경우에만 확인합니다. 이는 공유 Worker의 실제 비동기/after-commit 동작이나 플랫폼 인증 테스트를 대체하지 않습니다.

DB는 기존 `haksapick_b` 제한 계정으로 Supabase direct 또는 session pooler(5432)에 TLS로 접속합니다. H2는 자동 회귀 테스트 또는 명시적인 `dev` 로컬 실험에만 사용하며 배포 통합 검증 결과로 인정하지 않습니다.

### 실제 배포 환경

Backend는 `production,supabase` 프로필로 실행하며 실제 JDBC URL과 플랫폼 JWT issuer/JWK/audience를 주입합니다. `dev` 프로필과 개발용 게스트 인증은 운영에 포함하지 않습니다. DB 스키마는 validate-only이며 기존 A/B/C 테이블을 초기화하지 않습니다. C 테이블이 없는 신규 환경에서만 관리자가 [C 스키마](backend/db/provision-c.sql)를 적용합니다.

Core는 Backend에서만 접근할 수 있는 서버에 배포하고 동일한 내부 토큰을 주입합니다. Claude API 키는 Core에만 주입합니다. Frontend는 `npm ci && npm run build`로 생성된 dist를 플랫폼의 /tools/haksapick/에 배포하고, /api 프록시·호스트 tokenProvider·subscribeAuthChange·CommonResponse 어댑터를 실제 플랫폼에서 제공해야 합니다. 실제 배포 호스트와 플랫폼 인증/응답 규격, A 수집기 서비스 토큰 및 이벤트 호출 확인은 필수입니다. 운영 추천 Worker 및 유료 호출은 검증된 예산과 큐 운영 범위에 따라 명시적으로 활성화합니다.

### 운영 설정

| 환경변수 | 용도 |
| --- | --- |
| `CAMPUS_DB_URL`, `CAMPUS_DB_USER`, `CAMPUS_DB_PASSWORD` | 공통 서버 DB 접속 |
| `CAMPUS_JWT_ISSUER_URI`, `CAMPUS_JWT_JWK_SET_URI`, `CAMPUS_JWT_AUDIENCE` | C의 플랫폼 인증 검증 |
| `HAKSAPICK_CORE_INTERNAL_TOKEN` | Backend–Core 내부 인증 |
| `ANTHROPIC_API_KEY` | Core 전용 Claude API 키 |
| `HAKSAPICK_PAID_ENABLED` | 유료 AI 호출 허용 (기본 꺼짐) |
| `HAKSAPICK_RECOMMENDATION_ENABLED`, `B_RECOMMENDATION_WORKER_ENABLED` | 자동 추천 실행 (기본 꺼짐) |
| `HAKSAPICK_DAILY_MAX_CALLS`, `HAKSAPICK_DAILY_BUDGET_USD` | KST 일일 호출·비용 한도 |
| `HAKSAPICK_BUDGET_LEDGER_PATH` | Core의 영속 일일 비용 카운터 경로 (운영 시 필수 권장) |
| `B_RECOMMENDATION_DAILY_LIMIT` | Backend의 DB 기반 일일 추천 평가 횟수 제한 |

실제 API 키와 DB 비밀번호는 저장소에 포함하지 않습니다. 유료 호출은 검증 범위와 예산을 확정한 후에만 활성화합니다. `HAKSAPICK_BUDGET_LEDGER_PATH`를 지정하면 단일 호스트의 일일 호출·예약 비용이 재시작 후에도 유지됩니다. 이 파일은 서비스 데이터베이스가 아니라 비용 카운터만 저장합니다. 서버 이전 시 파일도 이전해야 하며 다중 호스트 통합 결제 한도는 별도로 관리해야 합니다. 최소 예약 금액은 일반 채팅 $0.40512, 추천 최대 출력 기준 $0.44096입니다. 실제 결제 한도는 공급자에서도 설정해야 합니다. 비용 장부 로그의 `settled_micro_usd`는 검증된 토큰 사용량에 대한 보수적 정산액, `unresolved_micro_usd`는 미확인·진행 중 예약액(구버전 장부의 이전 합계 포함)입니다. 기존 일일 사용량을 삭제하거나 임의로 환불하지 않습니다. 입력 토큰의 확실한 상한을 보장할 수 없어 호출당 최악의 예약액은 유지합니다.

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


### 사용자 시나리오 회귀 검증

- 채팅 기록은 인증된 사용자별 브라우저 탭의 sessionStorage에 최대 80개 메시지만 저장합니다. 새로고침 후 완료된 대화를 복원하되 미완료 유료 요청은 자동 재전송하지 않습니다. 새 대화 및 사용자 전환에서 정리합니다. 미승인 변경안은 기존 ID로 Backend에서 소유권, 버전, 유효기간을 다시 확인한 뒤에만 승인할 수 있습니다. 서버 장기 채팅 기록 저장 및 다른 기기 간 동기화는 제공하지 않습니다.
- 검색의 site_name은 활성 수집 게시판의 이름에 대한 별도 필터이고, 본문 키워드와 다릅니다. 검색 결과는 원문 후보이며 최종 지원 가능 여부를 보장하지 않습니다. 일부 명시적인 학년·재학 요건만 비교하며 다른 조건과 첨부파일은 확인이 필요합니다.
- 검색 결과의 중복 통합은 화면 표현만 바꾸며 원본 공지 ID, 버전, 추천 저장 키 및 알림 정책은 변경하지 않습니다.
- 변경안 승인, 일회성 검색, 공지 상세 조회, 사용자 분리 및 요청 제한은 실제 브라우저에서 추가 검증해야 합니다. 자동 회귀 테스트만으로 실제 Supabase 검색 정밀도나 Claude 의도 해석의 완전성을 보장하지 않습니다.
