# 로컬 통합 검증

검증일: 2026-12-18 · 코드 루트: C:\hnvWeb

## 자동 검사

| 대상 | 실행 | 결과 |
| --- | --- | --- |
| 프론트 | npm ci, npm run lint, npm test, npm run build | 6개 파일·46건 통과, 프로덕션 빌드 성공 |
| 백엔드 | gradlew.bat test bootJar --no-daemon --console=plain | 3개 suite·19건 통과, 실행 JAR 생성 성공 |

Claude의 프론트 리뷰 수정 이후 Codex가 뉴스 연도 전체 필터와 회귀 테스트 2건을 보완했다. year와 month를 동시에 API에 보내지 않고, 특정 연도의 전체 보기·월 보기·전체 연도로 전환할 수 있다. 실제 C:\hnvWeb 경로에서 검증했으며 백엔드의 별도 Windows 인코딩 옵션은 이 영문 루트에서는 필요하지 않았다.

백엔드 테스트의 상세 범위는 [백엔드 구현 보고](BACKEND_IMPLEMENTATION.md), 프론트 25개 문제의 수정은 [Claude 수정 보고](CLAUDE_FRONTEND_FIXES.md)를 참고한다. 기본 생성된 빈 contextLoads 테스트는 실제 HTTP·경계·초기화 테스트로 대체했다.

## 실제 프론트 프록시와 Spring 연결

Vite(127.0.0.1:5173) → /api/v1 → 실제 Spring(127.0.0.1:18080) → 독립 H2 파일 DB로 검증했다. H2는 테스트 classpath로만 실행하며 프로덕션 JAR에는 포함하지 않았다. 기존 MySQL 서비스·자격 증명·데이터에는 접근하지 않았다.

검증용 부트스트랩은 웹서버 없는 명령으로 admin/0000 계정을 만들고 종료했다. 이후 실제 HTTP 세션과 CSRF로 다음을 실행했다.

- 미로그인 관리 조회 401, 초기 로그인 후 requiresPasswordChange=true 확인.
- 변경 전 관리 조회 403 PASSWORD_CHANGE_REQUIRED, 새 비밀번호 변경 후 기존 로그인 401 및 재로그인 확인.
- 예시 연구원 1명·테마 3개·뉴스 3개 생성 및 공개. 메인 추천과 소개 저장 후 공개 재조회 반영 확인.
- 비공개 이메일이 공개 응답에 없는 것과 메인에 members/contactEmail/address 필드가 없는 것 확인.
- 숨김 글의 관리자 조회와 공개 404, 재공개, 삭제 글의 관리자 404 확인.
- 실제 year 필터 조회 성공.

실행 도구는 작업 준비 공간의 devtools/browser-smoke.init.gradle 및 browser-smoke.mjs다. 전용 HNV_BROWSER_CHECK 쿠키를 확인한 뒤에만 쓰기 요청을 보내며, 테스트 데이터와 고정 테스트 비밀번호는 이 검증 DB에만 사용한다. 이 도구는 제품의 런타임 목업이 아니다.

## 실제 브라우저

Orca 내장 브라우저에서 로컬 실제 API에 연결해 다음을 확인했다.

- PC 1440px 메인: 소개·대표 SVG·연구 테마·뉴스 배치와 이미지 로딩 확인. 연구원 미리보기·연락처·주소 없음.
- 관리자 폼으로 로그인 후 새 뉴스 작성 → 저장하고 공개 성공. 입력·버전·상태가 유지되고 편집 주소로 이동했다.
- 같은 글을 숨기고 저장 → 관리자에서 숨김 배지와 본문 유지 → 공개 상세에서 Page not found 확인.
- 모바일 관리자 편집과 People: viewport 390px, documentWidth 390px 확인. 뉴스의 연도·월 필터도 실제 화면으로 확인했다.
- People: 연구원 기본 SVG와 홈페이지·Google Scholar 아이콘 표시. 비공개 이메일 아이콘 없음.

대표 캡처는 screenshots/home-desktop.png, admin-mobile.png, news-mobile.png, people-mobile.png에 저장했다. 모바일 관리자 캡처는 편집 폼의 스크롤 중간 영역이다.

## 아직 검증하지 않은 외부 연결

- 실제 MySQL의 마이그레이션·세션·저장. 루트 .env가 아직 없다.
- 외부 S3 호환 저장소, Docker 이미지의 네이티브 WebP 실행, CDN 유지.
- Vercel 배포, 운영·프리뷰 API 프록시의 쿠키·업로드 상한.
- GitHub 업로드와 GitHub Actions 실행. 연결 도구 Contents 쓰기 403, 로컬 gh 로그인 없음으로 업로드가 차단되어 있다.

로컬 성공을 운영 배포 완료나 실제 MySQL 연결 성공으로 표현하지 않는다.
