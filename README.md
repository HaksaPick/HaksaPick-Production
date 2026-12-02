<div align="center">

# HaksaPick

**흩어진 학교 공지를 한곳에서, 나에게 필요한 소식은 놓치지 않도록.**

충남대학교 학생을 위한 공지 통합 탐색 · 개인 맞춤 추천 · 알림 서비스

![React](https://img.shields.io/badge/React-18-20232A?logo=react&logoColor=61DAFB)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.3.10-6DB33F?logo=springboot&logoColor=white)
![Python](https://img.shields.io/badge/Python-3.11%20%7C%203.12-3776AB?logo=python&logoColor=white)
![FastAPI](https://img.shields.io/badge/FastAPI-009688?logo=fastapi&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/Supabase-PostgreSQL-3ECF8E?logo=supabase&logoColor=white)

[프로젝트 소개](#프로젝트-소개) · [주요 기능](#주요-기능) · [이용 흐름](#이용-흐름) · [시스템 아키텍처](#시스템-아키텍처) · [실행 방법](#실행-방법) · [개발 기록](#담당-영역별-개발-기록)

</div>

## 2026-12-02 검색·추천 개선

현재 검색과 향후 설정 요청의 해석, 추천 처리 상태·중간 결과 표시,
관심 조건과 맞지 않는 추천 차단, 후보 조회 최적화와 실행기 정리를 반영했습니다.
[변경 범위·검증·한계](docs/PUBLICATION_20261202.md)에서 코드와 증거를 확인할 수 있습니다.
개발 순서·기술 회고·시연 캡처는 [B 저장소 PR #48](https://github.com/HaksaPick/haksapick-chat/pull/48)에 먼저 보존했습니다.

촬영 영상은 **추천 0건·확인 필요 2건**의 처리 중 상태에서 끝났습니다.
전체 추천 완료나 이번 수정 이후 신규 C 알림 도착까지 확인한 것은 아닙니다.
통합 코드 게시, main 병합과 운영 배포 상태는 PR에서 각각 구분합니다.

## 프로젝트 소개

장학금, 인턴십, 학사 일정, 교내 프로그램은 대학 본부와 학과, 여러 사업단의 게시판에 흩어져 있습니다. 학생은 여러 페이지를 반복해 방문해야 하며, 관심 있는 공지를 찾더라도 지원 대상이나 신청 기간을 직접 비교해야 합니다.

HaksaPick은 이러한 탐색 부담을 줄이기 위해 학교의 공개 공지를 모으고, 학생의 관심사와 학적 정보를 바탕으로 필요한 소식을 찾도록 돕는 팀 프로젝트입니다. 단순히 제목을 모아 보여주는 데 그치지 않고 **수집 → 개인화 판단 → 공지 전달**까지 연결합니다. 최종 신청은 학교 공지 원문에서 진행합니다.

| 기존 불편 | HaksaPick의 접근 |
| --- | --- |
| 여러 게시판을 반복해서 방문 | 공개 학교 공지의 통합 수집 및 원문 연결 |
| 많은 공지 중 필요한 소식을 직접 탐색 | 자연어 검색과 관심 조건에 따른 맞춤 공지 |
| 지원 자격·마감일을 일일이 확인 | 관련성, 지원 요건, 마감 상태와 판단 근거 표시 |
| 새로운 소식이나 신청 기회를 놓침 | 추천 결과에 따른 사이트 내부 알림과 미확인 관리 |

### 하나의 서비스, 세 가지 역할

```mermaid
flowchart LR
    S["대학 본부 · 학과 · 사업단"] --> A["A · 수집<br/>공지 원문 · 메타데이터"]
    A --> B["B · 개인화<br/>검색 · 판단 · 추천"]
    B --> C["C · 전달<br/>맞춤 공지 · 알림 · 피드백"]
    C --> U["학생<br/>확인 · 신청"]
    classDef collection fill:#e8f1ff,stroke:#527bb7,color:#17395c
    classDef personalize fill:#eee9ff,stroke:#7866b1,color:#35245c
    classDef delivery fill:#e6f4ee,stroke:#46876c,color:#194b37
    class A collection
    class B personalize
    class C delivery
```

이 저장소는 팀의 통합 서비스 저장소입니다. A 수집기는 별도 저장소에서 실행되고 공용 Supabase에 데이터를 저장합니다. B와 C의 실행 코드는 이 저장소의 공통 Frontend·Backend에 통합됩니다. A의 저장 완료 이벤트 수신 API는 구현되었으며 실제 수집기 호출 연결 및 운영 환경 검증은 남아 있습니다.

## 주요 기능

<table>
<thead><tr><th width="33%">A · 공지 수집 및 데이터 관리</th><th width="33%">B · AI 탐색 및 개인화</th><th width="34%">C · 맞춤 공지 및 알림</th></tr></thead>
<tbody><tr>
<td valign="top"><strong>여러 학교 게시판을 한곳으로</strong><ul><li>학교 게시판 목록·상세 공지 수집</li><li>게시판 우선순위별 정기 수집 및 수동 실행</li><li>제목·본문·게시일·출처·원문 URL 구조화</li><li>신규 공지 및 원문 변경 감지</li><li>첨부파일 이름·링크와 수집 성공·실패 기록 관리</li></ul></td>
<td valign="top"><strong>나에게 필요한 공지를 탐색</strong><ul><li>자연어 검색 및 후속 질문으로 결과 좁히기</li><li>선택형 학적 정보와 관심 조건 설정</li><li>포함·제외·중요도 및 변경안 검토·승인</li><li>관련성·지원 자격·마감 상태 평가</li><li>일회성 검색과 지속 수신, 현재·과거 추천 조회</li></ul></td>
<td valign="top"><strong>필요한 소식을 확인하고 관리</strong><ul><li>추천·확인 필요·자격 미충족·마감 분류</li><li>추천 이유·확인 사항·원문 링크 제공</li><li>맞춤 공지 목록·전체 개수·페이지 조회</li><li>알림 생성·중복 방지·미확인·읽음 관리</li><li>실시간 화면 갱신과 도움돼요·관련 없어요 피드백</li></ul></td>
</tr></tbody></table>

첨부파일은 A에서 이름과 링크를 수집하지만 현재 AI 분석 대상은 수집된 공지 본문입니다. 지원 자격이 불확실하면 확인 필요로 표시하며, 피드백만으로 관심 조건을 자동 변경하지 않습니다.

## 이용 흐름

### 학생은 어떻게 이용하나요?

예시: AI 관련 인턴십을 찾는 학생이 서비스에 들어와 관심사를 설정하는 상황입니다. 실제 공지나 추천 결과를 만들어 낸 예시가 아니라 이용 절차를 설명하는 시나리오입니다.

```mermaid
flowchart TD
    START["서비스 진입"] --> HOME["맞춤 공지 · 알림 · AI 채팅"]
    HOME --> SEARCH["채팅으로 공지 찾기"]
    SEARCH --> CARD["실제 검색 결과 · 원문 확인"]
    CARD --> AGAIN["후속 질문으로 범위 좁히기"]
    AGAIN --> CARD
    HOME --> PROFILE["내 정보 입력 또는 건너뛰기"]
    PROFILE --> PREF["관심 조건 요청"]
    PREF --> REVIEW{"변경안 검토"}
    REVIEW -->|"수정"| PREF
    REVIEW -->|"취소 / 이번에만"| HOME
    REVIEW -->|"승인"| SAVE["관심 조건 저장"]
    SAVE --> RESULT["맞춤 공지 분류 · 추천 이유"]
    RESULT --> ALERT["추천 알림 · 원문 · 피드백"]
    classDef search fill:#e8f1ff,stroke:#527bb7,color:#17395c
    classDef choice fill:#eee9ff,stroke:#7866b1,color:#35245c
    classDef result fill:#e6f4ee,stroke:#46876c,color:#194b37
    class SEARCH,CARD,AGAIN search
    class PROFILE,PREF,REVIEW,SAVE choice
    class RESULT,ALERT result
```

| 단계 | 사용자 경험 |
| --- | --- |
| 찾아보기 | “AI 인턴십 공지를 찾아줘.” → 실제 수집 공지와 원문 확인 |
| 설정하기 | “앞으로도 이런 소식을 받고 싶어.” → 제안된 조건 검토 및 승인 |
| 확인하기 | 추천 이유, 지원 자격, 확인할 사항, 마감 상태를 확인 |
| 관리하기 | 새 추천 알림 확인, 읽음 처리, 원문 이동, 피드백 |

별도 회원가입·로그인 화면은 만들지 않고 기존 플랫폼이 식별한 사용자 문맥을 사용합니다. 현재 관리자 PC의 로컬 검증 환경에서는 격리된 개발 게스트로 실행합니다.

## 시스템 아키텍처

### 전체 시스템

```mermaid
flowchart TB
    SCHOOL["학교 공개 게시판"]
    subgraph A["A · Data Collection"]
        JOB["GitHub Actions<br/>정기 / 수동 수집"]
        CRAWLER["Python Crawler<br/>Requests · BeautifulSoup"]
        JOB --> CRAWLER
    end
    subgraph DB["공용 Supabase · PostgreSQL"]
        DATA["공지 · 게시판 · 첨부 링크 · 수집 로그"]
        PREF["사용자 설정 · 추천 작업 · 분석 / 추천 기록"]
        NOTI["알림 · 읽음 · 피드백"]
    end
    subgraph SERVICE["HaksaPick 통합 서비스"]
        FE["React · TypeScript<br/>채팅 · 맞춤 공지 · 알림"]
        BE["Spring Boot<br/>공통 인증 · 사용자 API · 추천/알림 연동"]
        CORE["FastAPI · LangChain · LangGraph<br/>검색 · 개인화 판단"]
        FE <-->|"REST / SSE"| BE
        BE <-->|"내부 인증 API"| CORE
    end
    SCHOOL --> CRAWLER
    CRAWLER --> DATA
    CRAWLER -.->|"저장 완료 이벤트: 호출 연결 대기"| BE
    BE <-->|"조회"| DATA
    BE <--> PREF
    BE <--> NOTI
    CORE <-->|"구조화 응답"| LLM["Claude Haiku"]
    STUDENT["학생 / 플랫폼 호스트"] --> FE
```

실선은 구현된 데이터 흐름과 연결 구조, 점선은 실제 발신 측 연결이 남은 수집 완료 이벤트입니다. 운영 추천 Worker는 명시적으로 활성화해야 합니다.

### 데이터에서 추천·알림까지

```mermaid
flowchart LR
    subgraph A["A · 수집"]
        COL["게시판 수집"] --> PARSE["파싱 · 정규화"]
        PARSE --> VER["ID · content_hash<br/>신규 / 변경 구분"]
    end
    subgraph B["B · 분석"]
        CAND["후보 검색<br/>메타데이터 · BM25 Bigram"] --> COMMON["원문 공통 분석"]
        COMMON --> PERSONAL["개인별 관련성 · 자격"]
        PERSONAL --> POLICY["근거 검증 · 정책 분류"]
    end
    subgraph C["C · 전달"]
        LIST["맞춤 공지 · 분류 · 이유"] --> USER["학생 확인 · 피드백"]
        PUSH["알림 · 중복 방지<br/>커밋 후 SSE"] --> USER
    end
    VER --> CAND
    POLICY --> LIST
    POLICY -->|"알림 조건 충족"| PUSH
```

### 주요 엔지니어링 결정

| 영역 | 문제 | 구현 방식 |
| --- | --- | --- |
| A · 수집 | 여러 게시판의 서로 다른 수집 주기와 중복·변경 공지 | 우선순위별 Actions 스케줄, 게시판·게시글 번호 유일 키, SHA-256 내용 해시, 수집 기록 |
| B · 개인화 | 표현이 다른 검색어, 불명확한 자격 조건, 반복 LLM 비용 | 관련어 확장과 BM25 Bigram, 구조화된 LLM 응답, 공통 분석 캐시, 명시적 승인과 근거 검증 |
| C · 전달 | 추천 목록과 알림 상태 불일치, 반복 알림 | 추천 제공 인터페이스, 사용자·공지·버전 기반 알림 중복 방지, 트랜잭션 이후 SSE, 피드백 저장 |
| 공통 · 운영 | 서비스 간 인증·소유권·설정 분리 | C 기반 JWT subject, Backend 경유 접근, 제한 DB 권한, 내부 Core 인증 및 비용 한도 |

### 기술 스택

| 영역 | 기술 |
| --- | --- |
| A · 데이터 수집 (별도 저장소) | Python 3.12, Requests, BeautifulSoup, psycopg, FastAPI, GitHub Actions |
| B · AI Core | Python 3.11, FastAPI, Pydantic, Poetry, LangChain, LangGraph, Claude Haiku |
| 통합 Backend | Java 17, Spring Boot 3.3.10, Gradle, JPA/JDBC, JWT Bearer |
| 통합 Frontend | React 18, TypeScript 5.7, Vite 6, Tailwind 4, REST, fetch SSE |
| 공용 데이터베이스 | Supabase / PostgreSQL (자동 테스트 및 단독 개발: H2) |

## 저장소 구조

```text
HaksaPick-Production/
├── frontend/          통합 사용자 화면
├── backend/           공통 인증 · 설정 · 추천 · 알림 API
├── core/              AI 대화 · 검색 · 추천 엔진
├── run_host.py         통합 실행 · 검증 · 배포용 빌드
└── .env.host.example   관리자 환경 설정 템플릿

Database-Crawler/       A 수집기 (별도 저장소)
```

## 실행 방법

<details>
<summary>의존성 설치 · 관리자 설정 · 실제 DB 및 Claude 실행</summary>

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
| `--paid-service` | 서버가 식별한 여러 사용자의 실제 채팅·추천·알림. 사용자 ID 수동 지정 불필요, 공통 일일·비용 한도 유지 |
| `--paid-integration --test-owner <현재 브라우저의 UUID> --max-notice-attempts 20` | 지정한 사용자 한 명의 실제 채팅·추천·알림 처리. 실행당 분석 시도 20건, 기존 DB 일일 한도 및 Core 비용 한도 유지 |
| `--build-only` | 배포용 Backend JAR 및 Frontend dist 생성, DB/키 불필요 |

유료 모드에서는 호출 횟수와 일일 비용 한도를 설정합니다. 관리자 설정 파일에 값이 없으면 터미널에서 입력합니다. 서버를 실행한 터미널에서 Ctrl+C를 누르면 해당 실행에서 시작한 프로세스를 종료합니다.

기본 `python run_host.py`는 유료 호출 없이 실행합니다. Windows와 Linux에서 동일한 환경 변수와 실행 명령을 사용하며 필요한 서비스 포트는 .env.host에서 바꿀 수 있습니다. 기존 PowerShell 스크립트는 개발 서버 기반의 호환 실행 경로입니다.

UI 실행 모드에서는 공유 DB 롤백 테스트가 통과하고 skip되지 않았는지 확인한 뒤 JAR와 별도 `frontend/dist-local` 빌드를 생성합니다. 세 프로세스와 HTTP 응답을 확인하며 로그는 `.runtime/*.log`에 기록됩니다. Ctrl+C로 이 실행에서 시작한 프로세스를 종료합니다. 기본 주소 http://127.0.0.1:5175/tools/haksapick/. `dist-local`은 명시적인 loopback 검증 전용이며 공개 배포할 수 없습니다. 기본 production `dist`는 기존 플랫폼 인증/응답 계약을 요구합니다.

로컬 통합 실행은 `dev,supabase` 및 기존 개발용 게스트 인증이며 실제 공유 DB에 저장됩니다.
기본 실행과 `--paid-chat`에서는 추천 Worker가 꺼집니다. `--paid-integration`은 지정한 한 명만,
`--paid-service`는 서버가 식별한 여러 사용자의 작업을 처리합니다. 서비스 모드에서는 학적 저장·
관심 조건 승인·서비스 진입·명시적 새 추천 요청으로 등록된 작업을 공통 대기열에서 처리합니다.
주기적으로 과거 사용자 전체를 다시 등록하는 recovery는 로컬 서비스 모드에서 끄고,
기존 공통 일일 추천 평가 한도와 Core 호출·비용 장부를 유지합니다.
유료 smoke는 실제 Core와 한 공지를 사용하며 알림은 실제 정책이 허용하는 경우에만 확인합니다.
이는 공유 Worker의 실제 비동기/after-commit 동작이나 플랫폼 인증 테스트를 대체하지 않습니다.

시연 통합 모드에서는 시작 로그의 `Recommendation recipient`가 촬영 중인 브라우저의
사용자 ID와 같은지 확인합니다. 일반 창과 시크릿 창은 서로 다른 사용자입니다.
이 모드에서만 지정한 사용자의 Worker가 켜집니다. `--max-notice-attempts` 기본값은 5이며,
1~30 범위로 명시할 수 있습니다. 한도에 도달하면 `launch_attempt_limit` 사유를 기록하고
추가 분석을 멈춥니다. 이 설정은 공유 DB의 일일 한도 또는 Core의 호출·비용 한도를 늘리거나
기존 사용량을 초기화하지 않습니다. Windows 로컬 실행기는 Job Object로 서비스와 자식
프로세스를 관리해 실행기가 종료되면 함께 정리합니다. 이 보완은 로컬 시연 폴더의 변경이며
실제 DB·Claude 재실행 검증은 별도로 수행해야 합니다.

새 브라우저·시크릿 사용자도 수동 ID 지정 없이 처리할 때는 아래 모드를 사용합니다.
이미 켜진 서버는 재시작해야 모드 변경이 적용됩니다. 주소는 계속 localhost이며 외부 배포와는 별도입니다.

```powershell
python run_host.py --paid-service
```

개발용 공통 분석 기본값 30건으로 부족하면 `--daily-notice-limit 200`처럼 1~200 범위에서
명시할 수 있습니다. 이는 공지 평가 시도 횟수이며 기존 DB 사용량을 초기화하지 않습니다.
Core의 하루 호출 횟수 및 USD 비용 한도는 별도로 그대로 적용됩니다.

이 모드는 `--test-owner`와 함께 사용할 수 없습니다. 관심 조건·추천 결과·알림 소유자는
공통 Backend가 인증한 사용자에서 가져오며 클라이언트가 임의로 보낸 ID를 신뢰하지 않습니다.
기존 1인 시연의 실행당 5건 제한은 적용하지 않고 공통 DB 일일 제한 및 Core 비용 제한으로 처리량을
제어합니다. 신규 사용자에게 추천 결과가 반드시 존재한다는 의미는 아니며, 자격·마감·근거에 따라
확인 필요·자격 미충족 등으로 분류될 수 있습니다.

추천 목록의 로딩 표시와 읽기 전용 상태 조회 계약은
[추천 처리 상태](docs/RECOMMENDATION_PROGRESS.md)에 정리했습니다.

채팅·공지 분석·개인별 추천의 형식 검사 보완과 실제 모델 비교 결과는
[AI 출력 형식 오류 개선](docs/AI_OUTPUT_RELIABILITY.md)에 정리했습니다.
유료 실행의 `HAKSAPICK_DAILY_MAX_CALLS`는 1~600회, USD 한도는 0.44096~20 범위입니다.
이는 허용 상한이며 기본 설정은 예제 파일을 따릅니다. 호출·USD 한도와 누적 장부는
각각 계속 적용됩니다. 일일 상한 변경은 누적 사용량을 초기화하지 않습니다.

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

</details>

## 플랫폼 연동

<details>
<summary>플랫폼 인증 · API · DB · 운영 환경 설정</summary>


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

</details>

## 테스트

<details>
<summary>모듈별 자동 테스트 명령</summary>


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

</details>

## 검증 상태

| 검증 범위 | 결과 |
| --- | --- |
| 통합 기능 CI (3ee5ab6) | Frontend·Backend·Core·Windows/Linux 실행기·통합 범위 검사 6/6 성공 ([실행 결과](https://github.com/HaksaPick/HaksaPick-Production/actions/runs/46024705937)) |
| 실제 Supabase 공유 DB | 제한 계정 연결 및 테스트 사용자 롤백 성공 (이전 통합 실행) |
| 실제 Claude 통합 | 제안·승인·검색·추천 평가·테스트 사용자 분리 및 롤백 성공 (이전 유료 smoke) |
| B 담당 통합 전 브라우저 QA Round 02 | 24개 중 통과 14 / 부분 통과 9 / 판정 대기 1; 이후 수정 반영, 사용자 요청에 따라 추가 수동 회귀 생략 |
| 공유 추천 Worker·C 알림/SSE·A 실제 이벤트 | 운영 환경에서 추가 검증 필요 |
| 플랫폼 JWT·CommonResponse·외부 사용자 접속 | 실제 플랫폼 연결 및 배포 검증 필요 |

위 성공 기록은 각 검증 시점의 코드에 대한 결과이며 최신 코드의 모든 실제 운영 흐름을 보장하지 않습니다. 통합 전 B 담당자가 수행한 수동 QA의 상세 기록은 [담당 영역별 개발 기록](#담당-영역별-개발-기록)에서 별도로 확인할 수 있습니다.

## 담당 영역별 개발 기록

팀 전체의 구현과 운영 계약은 위에서 설명했습니다. 세부 설계, 개발 당시의 판단, 실험 및 검증 과정까지 살펴보고 싶은 분은 각 담당 영역의 독립 자료를 참고할 수 있습니다. 통합 저장소는 실행 코드와 기능 검증 코드를 중심으로 유지합니다.

| 영역 | 독립 개발 자료 |
| --- | --- |
| **A · 공지 수집 및 데이터 관리** | [수집기 저장소](https://github.com/HaksaPick/Database-Crawler) · [데이터 관리 진행 기록](https://github.com/HaksaPick/Database-Crawler/blob/main/A_데이터관리_진행상황_정리.pdf) · [API 명세](https://github.com/HaksaPick/Database-Crawler/blob/main/API_명세서_v2.pdf) |
| **B · 대화형 개인화 및 AI 추천** | [독립 개발 저장소](https://github.com/HaksaPick/haksapick-chat) · [개발 과정과 기술 회고](https://github.com/HaksaPick/haksapick-chat/tree/main/docs/technical-review) · [통합 전 QA](https://github.com/HaksaPick/haksapick-chat/blob/8b5571a9356fdc0bc191be8cce4a0f1c59cd6375/docs/evidence/production-qa/README.md) |
| **C · 공지·알림·피드백** | [문서 브랜치](https://github.com/HaksaPick/HaksaPick-Production/tree/docs/c) · [설계와 구현 기록](https://github.com/HaksaPick/HaksaPick-Production/blob/docs/c/C_HANDOFF.md) · [통합 후 검증 기록](https://github.com/HaksaPick/HaksaPick-Production/blob/docs/c/C_VERIFICATION.md) · [API 명세](https://github.com/HaksaPick/HaksaPick-Production/blob/docs/c/API_SPEC.md) · [통합 가이드](https://github.com/HaksaPick/HaksaPick-Production/blob/docs/c/INTEGRATION_C.md) |

<details>
<summary>B 담당자 개발 기록 — B는 어떻게 개발했는가?</summary>

B를 담당한 개발자가 요구사항을 정리하고 대화·검색·추천을 설계한 과정, 기술 도입 이유와 실험·검증, 통합 전 문제 발견 및 개선을 별도 저장소에 기록했습니다. 아래는 **B 개인 기여의 상세 자료**이며 팀 전체의 개발 기록을 대신하지 않습니다.

| 자료 | 살펴볼 내용 |
| --- | --- |
| [이해를 돕기 위한 B개발 내용 추가 자료](https://haksapick-technical-docs.vercel.app/b-guide.html) | 실제 화면으로 보는 공지 검색·관심 조건 승인, 사용 기술, 추천 설계와 검증 결과 (Vercel 인증 필요) |
| [사용자 흐름 기술 회고](https://github.com/HaksaPick/haksapick-chat/tree/main/docs/technical-review) | 사용자 경험별 문제·설계 선택·구현 흐름·개선 |
| [개발 절차](https://github.com/HaksaPick/haksapick-chat/blob/main/docs/DEVELOPMENT_PROCESS.md) | 요구사항에서 구현·검증까지의 과정 |
| [실험 및 재현 자료](https://github.com/HaksaPick/haksapick-chat/tree/main/docs/experiments) | 검색·LLM 평가 실험과 근거 |
| [성능 그래프 및 구조도](https://github.com/HaksaPick/haksapick-chat/tree/main/docs/figures) | 정량 평가와 엔지니어링 시각 자료 |
| [통합 전 Production QA — 고정 기록](https://github.com/HaksaPick/haksapick-chat/blob/8b5571a9356fdc0bc191be8cce4a0f1c59cd6375/docs/evidence/production-qa/README.md) | Round 01·02 실제 실행, 문제·수정·회귀 검증과 화면 증거 79장 |
| [QA 최신 기록](https://github.com/HaksaPick/haksapick-chat/tree/main/docs/evidence/production-qa) | 후속 문서 및 추가 개선 내역 |

개발 기록은 작성 시점의 설계·실험·검증 결과를 보존하며, 현재 통합 코드와 차이가 있을 수 있습니다. 비공개 저장소 자료는 접근 권한이 있는 사용자만 볼 수 있습니다. QA 화면은 본 저장소에 복제하지 않습니다.

</details>

A와 C의 자료는 각 담당 영역의 기록을 그대로 연결하며, 통합 전 문서는 당시 계약을 참고하는 용도입니다. 현재 실행·설정은 이 저장소의 코드와 README를 기준으로 확인합니다.

<details>
<summary>현재 제품의 제한 사항</summary>

- 동일 사용자·브라우저 탭의 sessionStorage에 완료된 대화 최대 80개를 저장합니다. 장기 채팅 기록과 기기 간 동기화는 제공하지 않습니다. 미승인 변경안은 서버의 소유권·버전·유효기간 재검증이 필요하며 미완료 유료 요청을 자동 재전송하지 않습니다.
- 게시판 검색은 활성 수집 게시판의 이름과 게시일을 사용합니다. 컴퓨터융합학부·인공지능학과·컴퓨터인공지능학부는 출처 검색 별칭으로 처리하며 사업단은 독립 출처로 유지합니다. 실제 학적 자격을 동일하게 간주하지 않습니다.
- 복합 지원 요건, 첨부파일 내용, 본문 누락 및 서로 다른 URL의 중복 공지는 추가 확인이 필요합니다. 검색 결과의 중복 통합은 화면 표현이며 원본 ID·버전·추천 저장 키를 바꾸지 않습니다.
- 자동 추천 Worker와 유료 호출은 기본 OFF입니다. A의 실제 이벤트 발신 연결, 공유 Worker, 실제 운영 알림/SSE, 플랫폼 JWT·CommonResponse 및 외부 사용자 접속 검증은 남아 있습니다.
- 실제 공지의 최종 신청 가능 여부는 학교 원문에서 확인합니다.

</details>
