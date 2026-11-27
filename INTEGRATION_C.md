# 공지·알림(C) 연동 가이드

기준: 2026-11-27. B 문서 `C_RECOMMENDATION_INTEGRATION.md`(feat/team-integration, c05c0e8)에 맞춰 C 쪽에서 할 수 있는 작업을 끝낸 상태다.
B 코드가 같은 서버에 들어오면 아래 2절의 연결만 하면 된다. Supabase 실제 연결과 B와 합친 상태의 실행은 아직 검증하지 않았다(7절).

## 1. C가 제공하는 것

### API (`/api/tools/haksapick` 아래, 모두 사용자 JWT Bearer)

| 방식 | 경로 | 내용 |
|---|---|---|
| GET | `/me/notices?cursor=…` | 맞춤 공지 한 페이지(30건). 응답 `items`, `totalCount`(이번 응답 항목 수), `nextCursor`(다음 페이지 번호 또는 null) |
| POST | `/me/notices/refresh` | 추천 계산 요청. 202 `{queued:true}`는 대기 등록이며 완료가 아님 |
| PUT / DELETE | `/me/notices/{noticeId}/feedback` | 피드백 저장(`{"feedback":"helpful"\|"not_relevant"}`) / 취소 |
| GET | `/me/notifications` | 알림 목록. 각 알림에 공지 정보(`notice`)를 붙임 |
| PATCH | `/me/notifications/{id}/read`, `/me/notifications/by-notice/read?noticeId=…` | 읽음 |
| GET | `/me/notifications/events` | SSE. 알림이 바뀌면 `notifications-changed` |
| POST | `/internal/recommendations/notifications` | 외부 서버용 알림 생성(`notice:notify` 권한). 통합 후 B는 쓰지 않음(2.2) |

자세한 필드는 `API_SPEC.md`.

맞춤 공지 한 건의 필드: `id`, `title`, `category`, `department`, `publishedAt`, `sourceUrl`, `reason`, `tags`, `noticeVersion`, `myFeedback`.
추천 분류 필드(`bucket` 등)가 오면 화면이 탭으로 나눠 보여 주고, 없으면 일반 목록으로 보여 준다.

### 표 (공용 Supabase `public`, 이름 앞 `c_`)

| 표 | 용도 |
|---|---|
| `c_notifications` | 사이트 내부 알림. 같은 (사용자, 공지, 버전)이면 한 번만 |
| `c_guest_sessions` | 개발 모드 게스트 세션 |
| `c_notice_feedback` | 맞춤 공지 피드백. 사용자 1명당 공지 1개에 하나. `owner_id`(JWT sub), `notice_id`, `notice_version`(A content_hash), `feedback`(`helpful`·`not_relevant`), `created_at`, `updated_at`. **B가 평가 참고 자료로 읽을 수 있다** |

표 정의는 `backend/src/main/resources/schema.sql`.

## 2. B가 연결할 곳

### 2.1 맞춤 공지: `RecommendationSource`

C의 맞춤 공지는 `notice/RecommendationSource`(추천 자리)에서 받는다. 지금은 `ExampleRecommendationSource`가 예시 두 건을 준다.
B 코드가 들어오면 **예시 구현을 지우고** B 서비스를 감싸는 구현 하나를 둔다. 둘 다 있으면 같은 타입 빈이 두 개라 서버가 시작되지 않는다.

```java
@Component
public class BRecommendationSource implements RecommendationSource {
    private final ObjectProvider<RecommendationIntegrationService> b;

    public BRecommendationSource(ObjectProvider<RecommendationIntegrationService> b) { this.b = b; }

    @Override
    public RecommendationPage current(String userId, int page, int size) {
        var service = b.getIfAvailable();   // supabase 프로필 + worker-enabled일 때만 있음
        if (service == null) return new RecommendationPage(List.of(), page, size, false);
        var p = service.current(userId, page, size);
        return new RecommendationPage(p.items().stream().map(c -> new NoticeResponse(
                c.id(), c.title(), c.category(), c.department(), c.publishedAt(), c.sourceUrl(),
                c.reason(), c.tags(), c.notice_version(), null)).toList(), p.page(), p.size(), p.hasMore());
    }

    @Override
    public void requestRefresh(String userId) {
        var service = b.getIfAvailable();
        if (service != null) service.enqueue(userId);   // 연결 안 된 사용자는 409, 화면은 무시함
    }
}
```

- 사용자 ID는 C가 토큰의 `sub`로 넘긴다. 요청 값으로 사용자를 바꾸지 않는다.
- B `RecommendationCard`와 C `NoticeResponse`는 `notice_version` → `noticeVersion`, `evaluated_at`은 사용하지 않는 것 말고는 같다.
- 페이지 변환(`hasMore` → `nextCursor`)과 피드백 붙이기는 C `NoticeController`가 이미 한다.

### 2.2 알림: B 어댑터

B의 `backend/integration-examples/CRecommendationNotificationAdapter.java`를 `com.haksapick.notification`에 넣는다.
C의 `NotificationService.createFromRecommendation` 시그니처, 인자 순서, 결과 상태(`CREATED`·`DUPLICATE`·`SKIPPED`), `notificationId`(UUID)와 맞는 것을 확인했다.
C는 받을 때 중복 방지만 하고 소유권·버전을 다시 검증하지 않는다(B 작업자가 보내기 직전에 확인하므로). 커밋 후 SSE는 그대로 나간다.

### 2.3 보안 설정

C의 `auth/SecurityConfiguration` 하나로 합치고 B의 `ChatSecurity`는 가져오지 않는다.

- 규칙: dev에서만 게스트 발급 공개, `/internal/**`는 `notice:notify`, 나머지는 모두 인증. B 채팅 경로는 "나머지"에 포함되어 별도 규칙이 필요 없다.
- JWT 검증: dev는 C가 만든 로컬 키, 그 밖에는 JWKS(`CAMPUS_JWT_ISSUER_URI`, `CAMPUS_JWT_JWK_SET_URI`). 운영 발급자는 싱크인사이트 올릴 때 정한다.

## 3. 합칠 때 겹치는 것

같은 경로의 파일 18개(나중에 올리는 쪽이 한 파일로 합친다):

- 서버: `backend/build.gradle`, `settings.gradle`, `gradlew`, `gradlew.bat`, `gradle/wrapper/` 2개, `src/main/resources/application.properties`
- 화면: `frontend/package.json`, `package-lock.json`, `vite.config.ts`, `tsconfig.json`, `index.html`, `src/main.tsx`, `eslint.config.js`
- 기타: `.gitignore`, `README.md`, `backend/README.md`, `frontend/README.md`

그 밖에:

| 항목 | C | B | 비고 |
|---|---|---|---|
| 시작 클래스 | `CampusNoticeApplication` | `BChatApplication` | 하나만 남긴다 |
| 포트 | 8080 | 8081 | 하나로 |
| DB 환경변수 | `CAMPUS_DB_URL`·`CAMPUS_DB_USER`·`CAMPUS_DB_PASSWORD` | `B_JDBC_URL`·`B_DB_USER`·`B_DB_PASSWORD` | 서버가 하나라 DB 연결도 하나. 이름을 하나로 |
| Supabase 프로필 | `supabase` | `supabase` | 같음. 둘 다 `ddl-auto=validate`, 표 자동 생성 안 함 |
| 개발·테스트 DB | H2(PostgreSQL 모드) | H2 | 같음 |
| 버전 | Spring Boot 3.3.10, Java 17 | 같음 | |
| 기본 프로필 | `production` | `local` | 하나로. C는 기본값으로 운영 설정을 요구해 실수로 개발 모드가 켜지지 않게 함 |
| JWT 설정 이름 | `app.jwt.*` (`CAMPUS_JWT_*`) | `haksapick.jwt.*` (`B_JWT_*`) | 보안 설정을 C 것으로 합치면 C 이름만 남음 |
| 테스트 공통 설정 | 없음 (테스트 클래스마다 DB 지정, `TestDatabase`) | `src/test/resources/application.properties` | 합치면 B 파일이 C 테스트에도 적용됨. C 테스트는 DB 주소를 직접 지정해 영향이 작지만 `ddl-auto` 등은 합칠 때 확인 |
| 화면 테스트 명령 | `npm test` = `src/*.test.*` | `scripts/test.cjs` (`src/features/chat/`) | 합치면 C의 `npm test`가 B 테스트를 돌리지 않음. 명령을 합쳐야 함 |

## 4. 지켜야 할 규칙

- **추천 계산(`enqueue`)은 서비스 진입 때 사용자마다 한 번만** 부른다. 실시간 신호, 재연결, 읽음, 화면 이동 때는 부르지 않는다. 화면은 이때 목록만 다시 읽는다.
- 화면은 실시간 신호를 받거나 맞춤 공지 화면을 열 때 목록을 다시 읽는다(SSE가 오지 않는 변경 대비).
- 피드백은 저장만 한다. 관심 조건을 바꾸거나 목록에서 숨기지 않는다.
- 브라우저는 Supabase를 직접 부르지 않는다. 키와 접속 정보는 서버 환경변수에만 둔다.

## 5. Supabase 준비 (통합 때 한 번)

`schema.sql`을 Supabase SQL 편집기에서 한 번 실행해 `c_` 표 3개를 만든다. 서버는 Supabase에서 표를 만들지 않는다(`spring.sql.init.mode=never`).
서버 실행: 프로필 `supabase`와 DB 환경변수(3절).

## 6. B에게 질문

1. `current`에서 추천 말고 다른 분류(확인 필요, 자격 미충족, 마감 지남)도 분류 이름과 함께 받을 수 있나요? C 화면은 탭이 준비되어 있습니다.
2. 전체 개수(`totalCount`)를 줄 수 있나요? 지금은 받은 개수로 표시하고 더 있으면 "N건+"로 보여 줍니다.
3. 공지 ID 목록으로 공지 정보(제목, 링크 등)를 찾을 방법이 있나요? 알림의 공지 정보를 `current`에서만 찾아서, 공지가 마감되거나 추천에서 빠지면 기존 알림이 "공지 정보를 확인할 수 없어요"로 보입니다.
4. A가 새 공지를 수집했을 때 B가 자동으로 계산을 시작하는 연결은 언제, 누가 하나요? 그 전까지는 C가 서비스 진입 때 한 번 요청합니다.
5. (참고) 피드백은 `c_notice_feedback`에 위 형태로 저장합니다. 평가에 쓰실 때 필요한 필드가 더 있으면 알려 주세요.

## 7. 검증 상태

| 항목 | 상태 |
|---|---|
| C 단독 테스트 | 서버 71개, 화면 76개 통과. 타입 검사, 코드 검사, 빌드 통과 |
| C 단독 실행 (dev, H2) | 출입증 검사(401·403), 진입 시 추천 요청 1회, 화면 이동 시 목록 재조회, 피드백 저장·새로고침 후 유지·취소, 모바일 표시 확인 |
| Supabase 실제 연결 | 미검증 (DB 접속 정보 필요) |
| B와 합친 실행 | 미검증 |
| 운영 JWT·공통 응답 형식 | 싱크인사이트 정보 대기 |

합친 뒤 C 화면에서 할 일(B 코드가 필요해 아직 안 함):

- 관심 조건 메뉴의 "준비 중" 화면을 B 채팅 화면으로 바꾼다.
- 오른쪽 "내 관심 조건" 요약 칸을 B 관심 조건 조회로 채운다.
