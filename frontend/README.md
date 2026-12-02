# HaksaPick Frontend

> 2026-12-02 검색·추천 안정성 변경과 상태 API를 반영했습니다.
> [이번 통합 범위·검증·한계](../docs/PUBLICATION_20261202.md)를 함께 확인해 주세요.

Node.js 22.x LTS / npm. React18·TypeScript5.7·Vite6·Tailwind4. AI 채팅, 선택형 학적 정보 입력, 관심 조건 변경안, 맞춤 공지 및 알림·피드백 화면을 제공한다.

이 폴더에서 실행한다.

```text
npm ci
npm run dev -- --host 127.0.0.1
npm run typecheck
npm test
npm run lint
npm run build
```

개발 API는 `/api/tools/haksapick`이고 `/api` 프록시로 Backend에 접근한다. dev 부트스트랩만 연결 쿠키를 사용하고 일반 API와 fetch SSE는 메모리의 JWT를 Bearer 헤더로 전달한다.

프로덕션 main 실행 전 `window.haksapickHost.tokenProvider`, `responseAdapter`, `subscribeAuthChange`가 필요하다. 인터페이스는 src/types.ts와 상위 README를 따른다. 호스트는 토큰 공급 상태를 먼저 바꾸고 로그아웃·계정 변경을 즉시 통지한다. 구독은 해제 함수를 반환한다. 미연결이면 명시적으로 안내하고 개발 발급기로 대체하지 않는다. 지정 CommonResponse는 정의 수령·어댑터 연결 대기다.

개발·배포 기본 화면 주소는 `/tools/haksapick/`다. Vite의 자산 base도 이 경로를 따른다. 개발 프록시 대상을 바꿀 때만 `CAMPUS_BACKEND_URL`을 사용한다.

토큰·비밀값을 VITE 변수나 localStorage에 넣지 않는다. LLM·DB에는 직접 접근하지 않으며 Backend API를 통해 실제 검색·개인화 기능을 사용한다. 채팅 세션은 사용자별 탭에 최대 80개 메시지를 저장하되 인증 토큰을 저장하지 않는다.

실제 통합 UI는 루트의 `python run_host.py --paid-chat`으로 실행한다. 이때 생성되는 `dist-local`은 loopback 전용이며 공개 배포하지 않는다. 운영용 `npm run build`의 `dist`는 플랫폼 호스트 어댑터가 필요하다. 자세한 환경·검증은 [루트 README](../README.md)를 참고한다.
