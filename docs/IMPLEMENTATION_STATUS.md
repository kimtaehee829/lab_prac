# HnV 구현 진행 상태

최신화: 2026-12-18. 사용자 개발 시작 승인에 따라 코드·Git 작업을 C:\hnvWeb에 통합했다. 업로드 대상은 kimtaehee829/lab_prac이다.

## 구현·검증 완료

- V5 실제 로컬 적용 완료: 사용자 승인 후 전체SQL백업, API 재시작. 계정·콘텐츠·첨부 포함17개 테이블 보존, 공개 홈 동일·이미지11개 정상다운로드·본문img12회 응답src 확인. 상세 reviews/V5_LOCAL_ROLLOUT.md. 외부 배포는 별도다.

- 이미지 주소를 저장하지 않음(V5, 브랜치 `feat/derived-media-urls`): `media.url` 열을 없애고, 주소는 `storage_key`와 현재 저장소 설정으로 매번 만든다. 뉴스 본문 HTML에는 `data-media-id`만 저장하고, 응답할 때 `src`를 채운다. 저장소를 옮겨도 DB를 고칠 필요가 없다. 백엔드 65건 통과, 로컬 데이터 복사본에서 V5 적용 후 모든 이미지가 새 주소로 열림을 확인.
- 문서 파일 첨부 완료: 뉴스·연구 테마 편집기의 ‘파일 첨부’, 공개 상세 맨 아래 내려받기 목록. 백엔드 65건·프론트 123건·빌드 통과, 별도 H2와 실제 API로 브라우저 확인. 로컬 MySQL hnv에 V4를 적용했고 기존 13개 테이블이 그대로임을 확인했다. reviews/DOCUMENT_ATTACHMENTS_INTEGRATION.md 참고.

- 사용자 요청으로 별도 이미지 관리 메뉴·페이지·구현을 제거했다. 콘텐츠 편집 안 업로드는 유지한다. 실제 루트 lint·109개 테스트·build통과, 기존 URL과 메뉴 부재 회귀검사 포함. reviews/REMOVE_MEDIA_MANAGEMENT.md 참고.

- 브랜드·편집 추가 개선 완료: 참여자 상한 제거, 테마 소형아바타, 관리자 역할별 목록, 본문 이미지 크기 저장, 원본구성 보존4배 로고와 군청색. 최신 프론트109건/백엔드53건 및 빌드 통과. 실제 API에서480px 저장·공개표시 확인. 기존13개 사용자테이블 보존. reviews/ADMIN_POLISH_INTEGRATION.md 참고.

- 관리자 후속 요청 반영: 이미지 선택 라이브러리 제거, 명확한 공개 문구, 역할별 정렬, 뉴스 본문 커서 사진 삽입, 아바타 참여자→People 초점. 최신 프론트94건/백엔드48건 및 빌드 통과. 실제 Spring에서 본문 저장·중복 방지·참여자 초점 확인 후5173에 반영. 기존 사용자13개 테이블 보존. reviews/ADMIN_EDITOR_FOLLOWUP_INTEGRATION.md 참고.

- 관리자 사용성 개선 완료: 화면 안 이미지 업로드, 메타데이터 입력 제거, 서식 편집기, 자동 뉴스 썸네일, 연구원·테마 순서 저장. 최신 프론트73건·백엔드43건 테스트 및 빌드 통과. 실제 Spring 브라우저 검증 후 MySQL에 V3 적용, 기존 계정·콘텐츠 13개 테이블 보존 확인. reviews/ADMIN_USABILITY_INTEGRATION.md 참고.

- 공개 화면(영어): 메인, 연도·월별 뉴스 목록/상세, People/프로필, 연구 테마 목록/상세.
- 관리자 화면(한국어): ID 로그인/초기 비밀번호 변경, 대시보드, 뉴스·연구원·테마 CRUD, 상태/삭제, 메인 편집·미리보기, 이미지 업로드/설명/삭제.
- Spring Boot 4.2 / Java21 / Gradle9.4.1: JPA CRUD, Flyway, Spring Security, JDBC 세션, credentialVersion, CSRF, 버전 충돌, 이미지 참조와 S3/개발 저장소·정리 작업. 코드는 domain/global 구조로 나눴다(PROJECT_STRUCTURE.md).
- 실제 코드 루트에서 프론트 린트·50개 테스트·빌드 및 백엔드 30개 테스트·bootJar 통과.
- 로컬 MySQL 8.0.46의 임시 DB에서 HTTP 테스트 25개와 V1·V2 마이그레이션 통과. 임시 DB는 삭제했다.
- 실제 Vite 프록시→Spring→독립 H2 DB 통합 검증 성공. 브라우저에서 로그인→뉴스 작성/공개→숨김→공개404 확인.
- PC 메인과 390px 관리자·연구원·뉴스 화면을 확인했고 대표 캡처를 보관했다.
- Antigravity에서 초기 SVG 2개와 출처 문서를 작성해 반영했고 실제 이미지 표시를 확인했다.
- Claude 초기 명세 리뷰 21건, 실제 프론트 리뷰 25건과 수정·회귀 검증 완료. Codex가 연도 전체 필터를 보완했다.
- Context7 설정을 코드 루트에 반영했으며 Claude가 React Router 문서 조회에 사용했다.
- 사용자 PATH에 Orca 경로 추가, 실제 실행 확인. Git 기능 브랜치에서 커밋·통합하며 기존 IDE 설정과 별도 lab_prac/는 보존했다.
- Vercel 환경별 API 프록시·SPA 경로와 GitHub CI 설정 작성. 실제 클라우드 실행 완료로 보고하지 않는다.

## 최종 리뷰

Claude가 백엔드를 리뷰했고(심각 0, 중간 3, 낮음 4) 7건 모두 수정했다. 근거: reviews/CLAUDE_BACKEND_REVIEW.md, reviews/BACKEND_REVIEW_FIXES.md. Codex가 인계된 62352ef·35e0eb6·0771aee와 주요 인증·저장소 코드를 검토했으며 작업을 막는 문제를 발견하지 못했다. 실제 MySQL 교착, S3·Docker·Vercel은 검증 범위 밖이다.

## 외부 연결 대기

- C:\hnvWeb\.env의 정보로 본 DB hnv를 생성하고 V1·V2 마이그레이션과 최초 관리자 생성을 완료했다. 브라우저에서 초기 로그인→필수 비밀번호 변경 화면을 확인했다. 새 비밀번호 지정은 사용자에게 남겨 뒀다.
- GitHub 연결 앱의 Contents 쓰기는 403 Resource not accessible by integration. 로컬 gh auth status도 미로그인이다. 초기 push는 실패했고 이후 코드는 로컬 커밋으로 보존했다.
- Vercel·API 서버·운영 DB·S3 서비스의 실제 연결 설정이 필요하다. 업로드·운영 배포는 수행하지 않았다.
- 로컬 주소 http://127.0.0.1:5173 은 최신 Spring과 실제 MySQL hnv DB에 연결된다. 실행 정보는 LOCAL_PREVIEW.md를 참고한다.

자세한 근거: reviews/INTEGRATION_CHECK.md, reviews/CLAUDE_FRONTEND_FIXES.md, reviews/BACKEND_IMPLEMENTATION.md.
