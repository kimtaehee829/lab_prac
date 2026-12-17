# Claude — 실제 프론트 리뷰 수정 작업

초기 코드 리뷰에 이어 별도의 구현 작업을 배정한다. 기존 리뷰 전용 지시와 달리 이번 작업에서는 아래 범위의 코드를 직접 수정한다. 사용자에게 이미 Codex 주 개발·Claude 리뷰 및 추가 독립 작업·Gemini 자산 분업 승인을 받았다.

작업 범위는 implementation/frontend/ 전체와 docs/reviews/CLAUDE_FRONTEND_FIXES.md뿐이다. C:\hnvWeb, backend, 기존 리뷰·명세, Git 브랜치나 원격은 수정하지 않는다. 부모 Codex는 frontend 파일을 수정하지 않는 동안, backend 구현 작업과 독립적으로 진행한다. 프론트 소스 원본은 implementation/frontend이고 부모가 C:\hnvWeb로 통합한다. package.json/package-lock과 tsconfig를 실제 C: 프로젝트에서 복사해 두었다. 필요 테스트 의존성 jsdom, Testing Library react/user-event, eslint-plugin-react-hooks는 부모가 설치해 package와 lock에 반영했다. implementation/frontend에서 npm ci 후 테스트할 수 있다. 의존성 버전 변경은 피하고 정말 필요하면 코디네이터에게 요청한다.

본인의 docs/reviews/CLAUDE_FRONTEND_REVIEW.md에서 재현한 FR-01~FR-25를 실제로 수정한다. 높음 5건과 중간 데이터 손실·잘못된 삭제·모바일 넘침 문제는 반드시 회귀 테스트로 검증한다. 핵심은 다음과 같다.

- 새 글은 목록 조회를 하지 않으며 입력 중 비동기 응답으로 초기화되지 않는다. useResource(path|null)는 경로별 데이터를 구분하고 다른 종류의 이전 데이터를 표시하지 않는다. 생성 직후엔 POST 응답으로 값·버전·상태를 유지하고 상세 GET 실패해도 저장한 값은 유지한다. kind와 id 변경 시 상태를 안전히 분리한다. ContentList key와 페이지 초기화.
- 저장 중 필드 잠금, PUT/PATCH 반환 객체로 로컬 버전·상태 갱신. 저장 후 reload로 추가 입력을 덮어쓰지 않는다. 409시 입력 보존과 최신본 조회·의도적 교체 방법. 숨기기→수정 순서로 임시 공개 방지, 부분 실패 시 실제 상태·이미 저장된 사실을 명확히 알린다.
- 만료 로그인에서 동일 탭 복구 가능. 편집 중 401에는 편집기 상태를 유지하고 재로그인할 수 있게 한다. 목록/대시보드는 로그인 이동 가능. 로그아웃401은 성공 처리. 403 PASSWORD_CHANGE_REQUIRED 처리. 비밀번호 변경 성공 안내가 Guard/router transition에 의해 사라지지 않게 한다.
- 연결 선택은 첫50개로 자르지 말고 전체 페이지 또는 검색/페이지 선택을 구현한다. 선택된 숨김/누락 ID는 삭제할 수 있는 행으로 표시하고 대표 이미지 등 없는 값도 현재선택임을 표시한다. 목록 삭제 후 마지막 페이지 보정, 이미지 목록 새로고침. 3개 추천/10개 키워드/공개 영문이름/URL 클라이언트 검증과 fieldErrors 접근성.
- 미리보기 클릭으로 입력을 버리지 않게 inert 등 적용. 저장 안 된 입력에서 내부/외부 이동과 새로고침 보호. BrowserRouter에서 useBlocker가 안 되는 점을 해결하며 data router 전환도 허용한다. 초기 로딩·만료·알수없는 관리자 경로·404 문구 처리.
- 모바일 사이드바 min-width:0 및 실제 폭 확인. site.labName/affiliation 변경을 메인에서 확인 가능. 업로드 이미지의 대체텍스트를 추상SVG 설명으로 덮지 않는다. researchKeywords 없는 카드 방어와 앱 오류 경계. 공개 프로필 링크는 HTTPS만 렌더링. 초기 뉴스 월 아카이브 로드 전 전체조회 깜빡임 제거, page/q URL 정규화. Hooks 검사 추가.

반드시 유지할 요구사항: 공개 영어·관리자 한국어, 메인 연구원 미리보기/연락처/주소 제외(푸터 포함), HnV 단일소속·팀/인턴/직원 없음, 뉴스숨김 관리자조회/삭제조회불가, 초기0000 로그인 후 변경필수, JSON+세션+CSRF 백엔드계약, Markdown rawHTML/임의본문이미지 비렌더링, 과한그림자 없음. 외부API/실제DB는 아직 없고 mock은 테스트 안에서만 사용한다. 런타임 목업을 실제동작처럼 추가하지 않는다.

Codex가 frontend/vercel.mjs와 test/deployment-config.test.mjs를 추가했다. 프로그램 Vercel 설정은 named export config이며 Preview는 PREVIEW_BACKEND_URL을 명시해야 하고 운영으로 fallback하지 않는다. 이 파일의 검수/수정도 허용한다. ESLint가 mjs Node globals를 알도록 설정하고 테스트가 통과하게 한다. npm run lint, npm test, npm run build를 모두 실행한다. 테스트는 부모에게 재현 증거를 제공할 수 있도록 FR-01~07, FR-11, FR-14 등을 의미 있는 컴포넌트 동작으로 검증한다. 컴포넌트 테스트가 라우터 변경과 함께 지나치게 깨지기 쉬운 문자열 스냅샷이 되지 않게 한다.

백엔드 계약에 변경이 꼭 필요하면 자체 가정으로 바꾸지 말고 Orca ask로 코디네이터에게 전달한다. CLI는 사용자 PATH를 추가했지만 현재 프로세스엔 아직 반영되지 않을 수 있다. 실행 파일의 정확한 경로는 C:\Users\kimha\AppData\Local\Programs\orca\resources\bin\orca.exe 이며 스킬/보고 명령도 이 경로를 사용한다. 다른 모델을 임의로 선택하지 않는다.

완료 보고는 수정한 FR 항목·검사 결과·실제 브라우저 확인 범위·해결 못 한 한계를 docs/reviews/CLAUDE_FRONTEND_FIXES.md에 기록하고 Orca worker_done으로 전달한다. 실패한 테스트나 아직 미확인인 실제API 통합을 성공으로 보고하지 않는다. 제안만 하고 멈추지 말고 지정 범위 내 수정을 완료한다.
Placement: this machine (local), the user named this Windows project path.
