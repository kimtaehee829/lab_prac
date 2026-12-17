# HnV 구현 진행 상태

2026-12-17 기준. 코드/Git 루트는 `C:\hnvWeb`, GitHub 대상은 `kimtaehee829/lab_prac`이다. 사용자 개발 시작 승인에 따라 이전 보류 상태를 해제했다.

## 완료한 작업

- 사용자 PATH에 Orca CLI 경로를 추가하고 실행 확인.
- 기존 Gemini CLI 대신 사용자가 요청한 Antigravity에서 이미지 작업 수행. SVG 2개와 출처 문서를 작성하고 프론트에 반영했다. 실제 사진을 사용한 것은 아니다.
- Claude가 초기 명세 리뷰 21건과 검수 목록 작성. 핵심 결정은 DEVELOPMENT_DECISIONS.md에 반영.
- C:\hnvWeb에 공식 Initializr의 Spring Boot 4.2/Java21/Gradle 프로젝트와 Vite/React/TypeScript 프로젝트 생성.
- 공개 화면: 메인, 월별 뉴스 목록·상세, People·프로필, 테마 목록·상세.
- 관리자 화면: ID 로그인, 필수 비밀번호 변경, 대시보드, 뉴스·연구원·테마 목록·편집·상태·삭제, 메인 편집·입력 미리보기, 이미지 관리.
- 실제 Spring API 연결을 전제로 상대 경로 /api/v1 클라이언트 구현. 토큰을 매 쓰기에 조회하고 CSRF 거절만 한 번 재시도한다. raw HTML·임의 본문 이미지는 Markdown에서 렌더링하지 않는다.
- 프론트 프로덕션 빌드, TypeScript/ESLint 검사, CSRF 재발급·미인증 오류·multipart 요청 테스트 3건 통과.
- Windows Application Control이 oxlint 네이티브 모듈을 차단해 JS 기반 ESLint로 교체했다. 지원 범위에 맞춰 TypeScript 6 사용.
- main 초기 안내, feat/project-setup, develop 통합, feat/public-site에서 실제 Git 개발 진행. IDE/계정/.env 제외.

## 진행할 작업

- Codex 구현 작업: Spring/MySQL/JPA·인증·관리 API·스토리지·통합 테스트. 현재 생성된 Spring 프로젝트만으로 API 구현이 완료된 것은 아니다.
- Claude 실제 프론트 코드 리뷰와 지적 수정.
- 실제 API 연결 후 PC·모바일 브라우저 검수와 SVG 렌더 확인.
- 관리자 UI/공개 콘텐츠 예외 처리, 저장·변경·삭제·세션 만료의 실제 통합 확인.

## 외부 연결 대기

- MySQL80 서비스는 실행 중이다. 사용자에게 C:\hnvWeb\.env로 기존 DB 접속 정보를 입력해 달라고 요청했다. 자격 증명은 추정·변경하지 않으며 아직 실제 DB 연결은 검증하지 않았다.
- GitHub 연결 도구로 저장소 읽기는 성공했으나 Contents 쓰기는 403 Resource not accessible by integration. 기존 Git 자격 증명도 없어 초기 push는 실패했다. 사용자의 gh auth login을 요청했으며 로컬 커밋은 유지했다. GitHub 업로드 완료로 보고하지 않는다.
- Vercel/API/MySQL/이미지 운영 서비스의 주소·설정은 아직 미정이며 실제 배포하지 않았다.
- 루트에 사용자 또는 외부 도구가 만든 것으로 보이는 lab_prac/가 발견되어 보존했다. Codex의 작업 루트는 그 하위가 아니라 C:\hnvWeb이다.
