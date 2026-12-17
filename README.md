# HnV Lab — Practice Website

삼육대학교 HnV 연구실 웹사이트 구축 연습 프로젝트입니다.

- React + TypeScript + Vite: 공개 화면(영어), 관리자 화면(한국어)
- Java 21 + Spring Boot 4.2: 인증과 콘텐츠 API
- MySQL: 콘텐츠·관리자·세션 저장
- Vercel: 프론트엔드 배포 대상; Spring·DB·이미지 스토리지는 별도 서비스

공개·관리자 화면과 Spring API를 구현하고 로컬에서 통합 검증했습니다. 로컬 MySQL 8.0에서도 백엔드 HTTP 테스트를 통과했습니다. 외부 이미지 저장소·Vercel 운영 배포는 아직 연결하지 않았습니다. 메인에는 연구원 미리보기·연락처·주소가 없으며 구성원은 HnV 단일 소속입니다. 팀·인턴·직원 분류는 없습니다.

## 로컬 준비

1. Node.js 24 이상, Java 21, MySQL을 준비합니다. 이번 로컬 검증에는 Node 26을 사용했습니다.
2. `.env.example`을 `.env`로 복사해 MySQL 정보를 입력합니다. 비밀번호와 `.env`는 Git에 올리지 않습니다.
3. `frontend`에서 `npm ci`를 실행합니다.
4. 프론트 개발 서버: `npm run dev`. 기본 주소는 `http://127.0.0.1:5173`이며 `/api`를 로컬 Spring `8080` 포트로 전달합니다.
5. backend에서 최초 한 번 관리자 초기화 명령을 실행합니다. 이미 있는 계정은 덮어쓰지 않습니다.

```powershell
.\gradlew.bat bootRun --args='--spring.profiles.active=local --spring.main.web-application-type=none --hnv.bootstrap-admin=true'
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

관리자 주소는 `/admin`, 초기 ID는 `admin`, 초기 비밀번호는 `0000`입니다. 로그인 직후 변경해야 관리 기능을 사용할 수 있으며 변경 후 재로그인합니다. 자세한 설정은 [backend 실행 안내](backend/README.md)를 참고하세요.

## 검증

frontend에서 `npm run build`, `npm run lint`, `npm test`를 실행합니다. backend에서는 `gradlew.bat test bootJar`를 실행합니다. 프론트 50건, 백엔드 29건과 양쪽 빌드가 실제 코드 루트에서 통과했습니다.

[통합 검증 보고](docs/reviews/INTEGRATION_CHECK.md)에는 프론트 프록시→실제 Spring→독립 H2 검증 DB의 로그인·저장·숨김/삭제 및 브라우저 결과를 기록했습니다. 실제 MySQL 연결 검증과 구분합니다. 실행 중인 연습 미리보기는 [로컬 미리보기 안내](docs/LOCAL_PREVIEW.md)를 참고하세요.

## 개발 문서

- [기능 명세](docs/FEATURE_SPEC.md), [API 명세](docs/API_SPEC.md), [개발 결정 사항](docs/DEVELOPMENT_DECISIONS.md)
- [역할 분배](AGENT_ROLES.md), [디자이너 전달](docs/FIGMA_HANDOFF.md), [이미지 출처](docs/IMAGE_CREDITS.md)
- [로컬·GitHub·Vercel 배포 준비](docs/DEPLOYMENT.md)
- [Figma 와이어프레임](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=5-2)

`.mcp.json`의 Context7 연결은 개발용 문서 조회 설정이며 앱 실행에 필요하지 않습니다. IDE 설정·AI 계정 설정·비밀값은 공유하지 않습니다.

## 브랜치

`main`은 검증된 기준, `develop`은 기능 통합입니다. `feat/project-setup`, `feat/public-site`, `feat/backend`, `feat/admin`, `assets/images`에서 작업하고 리뷰 후 통합합니다.
