# HnV 구현 진행 상태

최신화: 2026-12-18. 사용자 개발 시작 승인에 따라 코드·Git 작업을 C:\hnvWeb에 통합했다. 업로드 대상은 kimtaehee829/lab_prac이다.

## 구현·검증 완료

- 공개 화면(영어): 메인, 연도·월별 뉴스 목록/상세, People/프로필, 연구 테마 목록/상세.
- 관리자 화면(한국어): ID 로그인/초기 비밀번호 변경, 대시보드, 뉴스·연구원·테마 CRUD, 상태/삭제, 메인 편집·미리보기, 이미지 업로드/설명/삭제.
- Spring Boot 4.2 / Java21 / Gradle9.4.1: JPA CRUD, Flyway, Spring Security, JDBC 세션, credentialVersion, CSRF, 버전 충돌, 이미지 참조와 S3/개발 저장소·정리 작업.
- 실제 코드 루트에서 프론트 린트·46개 테스트·빌드 및 백엔드 19개 테스트·bootJar 통과.
- 실제 Vite 프록시→Spring→독립 H2 DB 통합 검증 성공. 브라우저에서 로그인→뉴스 작성/공개→숨김→공개404 확인.
- PC 메인과 390px 관리자·연구원·뉴스 화면을 확인했고 대표 캡처를 보관했다.
- Antigravity에서 초기 SVG 2개와 출처 문서를 작성해 반영했고 실제 이미지 표시를 확인했다.
- Claude 초기 명세 리뷰 21건, 실제 프론트 리뷰 25건과 수정·회귀 검증 완료. Codex가 연도 전체 필터를 보완했다.
- Context7 설정을 코드 루트에 반영했으며 Claude가 React Router 문서 조회에 사용했다.
- 사용자 PATH에 Orca 경로 추가, 실제 실행 확인. Git 기능 브랜치에서 커밋·통합하며 기존 IDE 설정과 별도 lab_prac/는 보존했다.
- Vercel 환경별 API 프록시·SPA 경로와 GitHub CI 설정 작성. 실제 클라우드 실행 완료로 보고하지 않는다.

## 최종 리뷰

Claude에게 백엔드 인증·비공개 데이터·동시 수정·이미지 참조/정리의 최종 코드 리뷰를 배정한다. 리뷰 전에는 최종 통합 완료나 운영 준비 완료로 단정하지 않는다.

## 외부 연결 대기

- MySQL80 서비스는 실행 중이나 C:\hnvWeb\.env가 아직 없다. 접속 정보를 추정·변경하지 않았으며 실제 MySQL 연결은 미검증이다.
- GitHub 연결 앱의 Contents 쓰기는 403 Resource not accessible by integration. 로컬 gh auth status도 미로그인이다. 초기 push는 실패했고 이후 코드는 로컬 커밋으로 보존했다.
- Vercel·API 서버·운영 DB·S3 서비스의 실제 연결 설정이 필요하다. 업로드·운영 배포는 수행하지 않았다.
- 로컬 검증 주소 http://127.0.0.1:5173 은 독립 H2 DB이며 실제 MySQL과 다르다. 실행 정보는 LOCAL_PREVIEW.md를 참고한다.

자세한 근거: reviews/INTEGRATION_CHECK.md, reviews/CLAUDE_FRONTEND_FIXES.md, reviews/BACKEND_IMPLEMENTATION.md.
