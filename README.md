# HnV Lab — Practice Website

삼육대학교 HnV 연구실 웹사이트 구축 연습 프로젝트입니다.

- React + TypeScript + Vite: 공개 화면(영어), 관리자 화면(한국어)
- Java 21 + Spring Boot 4.2: 인증과 콘텐츠 API
- MySQL: 콘텐츠·관리자·세션 저장
- Vercel: 프론트엔드 배포 대상; Spring·DB·이미지 스토리지는 별도 서비스

앱은 개발 중이며 아직 운영 배포되지 않았습니다. 문서와 Figma 와이어프레임을 바탕으로 기능 브랜치에서 구현합니다. 메인 화면에는 연구원 미리보기·연락처·주소가 없습니다. 구성원은 HnV 단일 소속이며 팀·인턴·직원 분류를 두지 않습니다.

## 로컬 준비

1. Node.js 22.12 이상, Java 21을 준비합니다.
2. `.env.example`을 `.env`로 복사해 MySQL 정보를 입력합니다. 비밀번호와 `.env`는 Git에 올리지 않습니다.
3. `frontend`에서 `npm ci`를 실행합니다.
4. 프론트 개발 서버: `npm run dev`. 기본 주소는 `http://127.0.0.1:5173`이며 `/api`를 로컬 Spring `8080` 포트로 전달합니다.
5. 백엔드 실행·최초 관리자 생성 명령은 백엔드 구현 검증 후 추가합니다. 현재는 API가 실행되지 않으면 화면에 연결 오류를 표시합니다.

## 검증

`frontend`에서 `npm run build`, `npm run lint`, `npm test`를 실행합니다. 백엔드 통합 검증과 실제 MySQL 연결 확인은 별도로 기록합니다. 테스트 DB의 성공을 실제 MySQL 검증으로 취급하지 않습니다.

## 개발 문서

- [기능 명세](docs/FEATURE_SPEC.md), [API 명세](docs/API_SPEC.md), [개발 결정 사항](docs/DEVELOPMENT_DECISIONS.md)
- [역할 분배](AGENT_ROLES.md), [디자이너 전달](docs/FIGMA_HANDOFF.md), [이미지 출처](docs/IMAGE_CREDITS.md)
- [Figma 와이어프레임](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=5-2)

`.mcp.json`의 Context7 연결은 개발용 문서 조회 설정이며 앱 실행에 필요하지 않습니다. IDE 설정·AI 계정 설정·비밀값은 공유하지 않습니다.

## 브랜치

`main`은 검증된 기준, `develop`은 기능 통합입니다. `feat/project-setup`, `feat/public-site`, `feat/backend`, `feat/admin`, `assets/images`에서 작업하고 리뷰 후 통합합니다.
