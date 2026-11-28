# 공지·알림(C 담당) 검증 기록

맞춤 공지, 알림, 피드백 기능을 통합 저장소 코드로 다시 확인한 기록입니다.

## 1. 실행 기준

| 항목 | 내용 |
|---|---|
| 확인 날짜 | 2026-11-28 |
| 기준 코드 | `main` 브랜치 `fd39c0f` (B 채팅·추천 통합 후) |
| 실행 환경 | Windows 11, Java 17, Node.js, `dev` 프로필 (H2 메모리 DB, 예시 추천 소스) |
| 서버 테스트 | `backend`에서 `./gradlew clean test build` |
| 화면 테스트 | `frontend`에서 `npm run typecheck`, `npm run lint`, `npm test`, `npm run build` |

## 2. 자동 테스트 결과

| 구분 | 전체 | 통과 | 건너뜀 | 실패 |
|---|---|---|---|---|
| 서버 전체 (B 테스트 포함) | 99 | 94 | 5 | 0 |
| 서버 중 C 담당 테스트 | 71 | 71 | 0 | 0 |
| 화면 전체 (B 테스트 포함) | 110 | 110 | 0 | 0 |
| 화면 중 C 담당 테스트 | 76 | 76 | 0 | 0 |

- 건너뛴 5개는 B 쪽 테스트이며, 실제 PostgreSQL이나 유료 연동이 있어야 돌아갑니다 (`PaidSharedFlowTest` 1, `RecommendationCrosspostPostgresTest` 3, `SharedDatabaseRollbackTest` 1).
- 화면 타입 검사, 린트, 빌드도 모두 통과했습니다.

### 2.1 서버 테스트가 확인하는 내용 (C 담당 71개)

| 테스트 | 개수 | 확인 내용 |
|---|---|---|
| JwtBoundaryTest | 2 | 토큰이 없거나 잘못되면 401 |
| ProductionSecurityTest | 3 | 운영에서 외부 토큰(JWKS)으로 사용자 확인, 발급처·대상·만료가 틀리면 거절 |
| ProductionConfigurationTest | 3 | 운영에서 토큰 발급처 설정이 없으면 서버가 시작되지 않음 |
| GuestIdentityTest / GuestIdentityHttpTest | 10 / 3 | 게스트 토큰 발급·갱신, 만료·위조 토큰 거절, 쿠키만으로는 인증 불가, 게스트는 내부 API 호출 불가, 경로를 바꿔 인증을 우회할 수 없음 |
| NoticeControllerTest / NoticeIdHttpTest | 1 / 2 | 맞춤 공지 조회, 특수 문자가 든 공지 ID 처리, 비었거나 너무 긴 ID 거절 |
| NoticeRecommendationSourceTest | 5 | 토큰 사용자의 추천만 공지 목록으로 보여 줌, 다음 페이지 처리, 잘못된 커서 거절, 추천 새로 요청 |
| NoticeFeedbackTest | 4 | 피드백 저장·변경·취소, 내 추천 공지에만 저장 가능 |
| NotificationControllerTest | 8 | 알림 목록, 읽음 처리, 다른 사람 알림 접근 차단 |
| NotificationServiceTest / NotificationRepositoryTest | 4 / 4 | 내 알림만 조회·읽음 처리, 읽음 시각 유지, 중간 실패 시 되돌림 |
| NotificationPersistenceTest | 3 | DB 저장, 같은 사용자·공지·버전 알림 중복 거절 |
| NotificationExpiryBoundaryTest | 1 | 토큰이 만료된 연결은 변경 신호를 받지 않음 |
| NotificationEventsTest | 6 | 커밋된 경우에만 변경 신호(SSE) 전송, 롤백 시 전송 안 함 |
| RecommendationNotificationTest | 12 | 추천 결과로 알림 생성, 같은 추천이 동시에 와도 알림 1건만 생성 |

### 2.2 화면 테스트가 확인하는 내용 (C 담당 76개)

| 파일 | 개수 | 확인 내용 |
|---|---|---|
| noticeActions | 17 | 목록 새로고침, 추천 요청, 피드백 저장·취소 |
| guestSession | 13 | 게스트 세션 저장과 재발급 |
| display | 8 | 날짜·건수 표시 |
| notificationApi | 8 | 알림 API 호출과 응답 처리 |
| noticeBuckets | 7 | 추천 / 확인 필요 / 자격 미충족 분류 |
| noticeApi | 7 | 공지 API 호출과 다음 페이지 처리 |
| notificationEvents | 6 | 변경 신호 수신 시 목록 다시 조회 |
| responseAdapter | 3 | 서버 응답 형식 변환 |
| NoticeLink | 3 | 원문 링크 열기와 읽음 처리 |
| noticeService | 2 | 추천 요청, 피드백 요청 |
| viteProxy | 2 | 개발 서버 API 연결 설정 |

## 3. 수동 확인

### 3.1 API (`dev` 서버, curl)

| 확인 | 결과 |
|---|---|
| 토큰 없이 맞춤 공지 요청 | 401 |
| 가짜 토큰으로 요청 | 401 |
| 게스트 토큰으로 요청 | 200 |
| 게스트 토큰으로 내부 알림 생성 API 호출 | 403 |
| 게스트 A가 공지에 "도움돼요" 저장 | A에게만 `myFeedback=helpful`, 게스트 B에게는 `null` |
| 없는 공지에 피드백 저장 | 404 |
| 피드백 취소 | `myFeedback=null` |
| 추천 새로 요청 (`POST /me/notices/refresh`) | 202 |

### 3.2 화면 (브라우저, 1280px / 375px)

| 확인 | 결과 |
|---|---|
| 처음 들어온 게스트의 화면 진입 | 공지·알림·관심 조건 조회만 하고 추천 요청은 보내지 않음 (관심 조건과 학적 정보가 없으면 요청하지 않는 통합 규칙대로 동작) |
| "도움돼요" 클릭 후 새로고침 | 선택 상태 유지 |
| 다시 클릭해 취소 후 새로고침 | 선택 해제 상태 유지 |
| 알림 화면으로 갔다가 맞춤 공지로 돌아옴 | 공지 목록을 다시 조회 |
| 분류 탭 (예시 데이터) | 추천 2 / 확인 필요 2 / 자격 미충족 1, 탭마다 건수대로 표시 |
| "지난 공지 포함" 켜기 / 끄기 | 2건 → 4건 → 2건 |
| 알림이 없을 때 | "아직 받은 알림이 없어요" 안내 표시 |
| 모바일 폭(375px) | 맞춤 공지, 알림 화면 모두 가로 넘침 없음 |

## 4. 확인하지 못한 것

- **실제 알림 생성 화면**: `dev`에서는 예시 추천 소스를 쓰기 때문에 알림이 만들어지지 않습니다. 알림 생성 규칙은 자동 테스트(2.1)로만 확인했습니다.
- **추천 새로 요청의 실제 결과**: `dev`에서는 202 응답까지만 확인했습니다. 실제 추천 계산은 B의 추천 처리기와 Supabase가 연결된 환경에서 확인해야 합니다.
- **플랫폼 로그인**: 운영 토큰 발급처가 아직 없어 게스트 토큰으로만 확인했습니다. 운영 토큰 검증은 설정 테스트(ProductionSecurityTest, ProductionConfigurationTest)로만 확인했습니다.
- **Supabase에서의 실행**: 제한 계정이 아직 없어 이번 확인은 H2로만 했습니다.
