# HaksaPick Backend

> 2026-12-02 검색·추천 안정성 변경과 상태 API를 반영했습니다.
> [이번 통합 범위·검증·한계](../docs/PUBLICATION_20261202.md)를 함께 확인해 주세요.

Java17 / Spring Boot3.3.10 / Gradle / PostgreSQL(Supabase)·H2 / JWT resource server.

Windows:

```powershell
.\gradlew.bat bootRun --args='--spring.profiles.active=dev --server.address=127.0.0.1'
.\gradlew.bat clean test build
```

macOS/Linux는 `./gradlew`를 사용한다.

DB:
- dev: 로컬 H2 파일 `backend/data/campus-notice-dev` (PostgreSQL 호환 모드, 비밀번호 없음). 시작할 때 `schema.sql`로 표를 만든다.
- 공용 Supabase: 프로필에 `supabase`를 추가하고 `CAMPUS_DB_URL`·`CAMPUS_DB_USER`·`CAMPUS_DB_PASSWORD`를 환경변수로 준다. 예: `--spring.profiles.active=dev,supabase`. 공유 DB의 표를 자동 생성하지 않는다. 기존 A/B/C 테이블을 사용하며 `ddl-auto=validate`, `sql.init.mode=never`를 유지한다. C 테이블이 없는 신규 환경에서만 관리자가 [provision-c.sql](db/provision-c.sql)을 검토·적용한다. 개발용 schema.sql을 공유 DB에 실행하지 않는다.
- 테스트: 클래스마다 H2 메모리 DB를 쓴다 (`TestDatabase`).
- 기본(production) 프로필은 DB 주소 기본값이 없어 `CAMPUS_DB_URL` 없이 시작하지 않는다.

기본 프로필은 production이다. 별도 dev 지정 없이 실행하면 플랫폼 JWT 설정·응답 어댑터가 필요하다. dev 프로필만 로컬 게스트 JWT를 발급한다. 일반 API는 dev에서도 Bearer 없이 접근할 수 없다.

운영 연결에는 issuer/JWK/audience 설정과 `ApiResponseAdapter` 빈이 필요하다. 지정 CommonResponse 정의가 아직 없어 dev 어댑터를 운영 기본값으로 사용하지 않는다. 외부 응답 원본을 받은 뒤 success/error 메서드가 해당 원본 객체를 반환하게 등록한다.

B 채팅·검색·추천과 C 알림·피드백은 동일한 JWT subject를 사용한다. A 수집 완료 API는 서비스 JWT `recommendation:enqueue`, 외부 알림 전달은 `notice:notify` 권한을 요구한다. Core는 `B_CORE_URL`, `B_CORE_RANK_URL`, `B_CORE_RECOMMEND_URL`과 내부 토큰을 설정해 연결한다. SSE 성공은 text/event-stream이며 토큰 만료 시 연결을 종료한다.

실제 공유 DB·Claude 통합 실행 및 배포 설정은 [루트 README](../README.md)를 따른다. `dev` 단독 실행은 H2 기반 개발용이며 운영 검증으로 간주하지 않는다. 자동 추천 Worker는 기본 비활성화한다.
