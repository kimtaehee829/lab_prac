# HnV 프로젝트 폴더 구조 검토안

문서 상태: 사용자 개발 시작 승인 · 이 구조를 기준으로 구현 진행 · 2026-12-17

## 1. 작업 위치와 시작 조건

- 실제 코드·Git 작업 루트: `C:\hnvWeb`
- GitHub 저장소: `kimtaehee829/lab_prac`
- 사용자가 와이어프레임 검토 후 역할을 분배해 개발 시작을 지시했다. 기존 보류 상태는 해제했다.
- C:\hnvWeb에 Git·frontend/·backend/·docs/를 생성했고 기능 브랜치에서 구현한다. 기존 .idea/와 사용자 또는 외부 도구가 만든 lab_prac/는 보존한다.
- 앱 코드·설정은 승인된 범위에서 작성하며 실제 업로드·배포 여부는 [구현 상태](IMPLEMENTATION_STATUS.md)에 별도로 기록한다.

관련 문서: [기능 명세](FEATURE_SPEC.md), [API 설계](API_SPEC.md), [역할 분담](../AGENT_ROLES.md).

## 2. 제안하는 전체 구조

아래는 구현 기준 구조다. 세부 파일은 개발에 필요한 만큼 생성하며 실제 완료 범위는 구현 상태 문서로 확인한다.

```text
C:\hnvWeb\
├── README.md                      # 로컬 실행·관리자 초기 설정·배포 안내
├── AGENT_ROLES.md                 # Codex·Claude·Gemini 담당 범위
├── .gitignore                    # 비밀값·빌드 결과·로컬 DB 제외
├── .env.example                  # 로컬 MySQL 등 변수 이름·작성 안내
├── compose.yaml                  # 로컬 개발용 MySQL
├── docs/
│   ├── FEATURE_SPEC.md            # 화면·기능·완료 조건
│   ├── API_SPEC.md                # REST API·인증·데이터 계약
│   ├── PROJECT_STRUCTURE.md       # 이 구조 검토안
│   ├── IMAGE_CREDITS.md           # 초기 이미지·아이콘 출처
│   ├── FIGMA_HANDOFF.md           # Figma 링크·수정 안내
│   ├── WIREFRAME_SPEC.md          # 화면 구성과 와이어프레임 범위
│   ├── DEVELOPMENT_DECISIONS.md   # 승인 이후 계약·구현 결정
│   ├── IMPLEMENTATION_STATUS.md   # 검증 결과·외부 연결 상태
│   ├── DEPLOYMENT.md             # 로컬 실행·GitHub·Vercel 설정
│   └── reviews/                  # 초기 리뷰·코드 리뷰·검증 보고
├── frontend/                     # React + TypeScript + Vite
│   ├── package.json
│   ├── package-lock.json
│   ├── index.html
│   ├── vite.config.ts
│   ├── tsconfig.json
│   ├── vercel.json                # SPA 경로와 /api 프록시 설정
│   ├── .env.example              # 공개 가능한 프론트 변수 안내
│   ├── public/
│   │   └── images/               # Gemini가 준비한 초기 이미지
│   └── src/
│       ├── main.tsx
│       ├── app/                  # 앱 시작·라우터·관리자 접근 가드
│       ├── pages/
│       │   ├── public/           # 메인·뉴스·People·연구 테마
│       │   └── admin/            # 로그인·비밀번호 변경·각 관리 화면
│       ├── features/
│       │   ├── auth/             # ID 로그인·필수 비밀번호 변경·세션
│       │   ├── news/             # 뉴스 폼·공개 상태·월별 필터
│       │   ├── members/          # HnV 프로필·역할·소셜 링크 아이콘
│       │   ├── themes/           # 연구 테마
│       │   ├── site/             # 메인 콘텐츠 편집·추천 항목
│       │   └── media/            # 이미지 업로드·선택
│       ├── components/           # 메뉴·버튼·입력·배지·아이콘 등 공통 UI
│       ├── lib/                  # API 클라이언트·CSRF·오류 처리
│       └── styles/               # 색상·레이아웃·테두리·반응형
└── backend/                      # Spring Boot, Gradle
    ├── build.gradle
    ├── settings.gradle
    ├── gradlew
    ├── gradlew.bat
    ├── gradle/wrapper/
    ├── Dockerfile                # API 서버 배포용
    ├── .env.example              # DB·스토리지 등 비밀 변수 이름 안내
    └── src/
        ├── main/
        │   ├── java/kr/ac/syu/hnv/
        │   │   ├── HnVApplication.java
        │   │   ├── domain/       # 기능별 폴더, 안에 controller·dto·entity·repository·service
        │   │   │   ├── admin/    # 관리자 계정 조회·비밀번호 변경·최초 생성
        │   │   │   ├── auth/     # 로그인·로그아웃·CSRF·로그인 시도 제한
        │   │   │   ├── news/
        │   │   │   ├── member/
        │   │   │   ├── theme/
        │   │   │   ├── site/     # 메인 화면과 추천 항목 설정
        │   │   │   ├── media/    # 이미지 처리·정리 작업, storage/에 로컬·S3 저장소
        │   │   │   ├── organization/ # 역할별 조회만; 팀 엔티티·CRUD 없음
        │   │   │   └── dashboard/    # 관리자 첫 화면 조회만
        │   │   └── global/
        │   │       ├── common/   # 공통 엔티티·행 잠금·페이지·검색
        │   │       ├── config/   # Security·세션·스토리지·시계 설정
        │   │       ├── exception/# 오류 코드와 오류 응답
        │   │       └── security/ # 로그인 세션 정보·매 요청 계정 확인
        │   └── resources/
        │       ├── application.yml
        │       ├── application-local.yml
        │       └── db/migration/ # Flyway 스키마 변경
        └── test/java/kr/ac/syu/hnv/
            ├── BackendHttpTests.java # 실제 HTTP로 인증·공개 범위·저장 검증
            ├── BootstrapTests.java   # 최초 관리자 생성 검증
            └── domain/           # 이미지·저장소·발행 월 단위 검증
```

필요한 파일만 개발 단계에 맞춰 생성한다. Java 패키지 경로 `kr.ac.syu.hnv`도 제안값이며 학교가 지정한 패키지명이 아니다. 테스트는 인증·데이터 공개·저장처럼 동작 확인이 필요한 부분을 중심으로 작성한다.

## 3. 이렇게 나누는 이유

| 위치 | 역할 | 주 담당 |
| --- | --- | --- |
| `frontend/` | 방문자·관리자 웹 화면, Vercel 프로젝트 루트 | Codex |
| `backend/` | Spring API·권한·MySQL·이미지 저장 연동 | Codex |
| `frontend/public/images/` | 처음 사용할 정적 이미지 | Gemini |
| `docs/IMAGE_CREDITS.md` | 이미지·아이콘 출처·사용 조건 | Gemini |
| `docs/` | 명세·설계·운영 설명 | Codex, Claude 검토 |

- 프론트 공개·관리 화면은 같은 앱에 두되 페이지 경로와 기능 폴더로 구분한다.
- 백엔드는 기능별로 `controller`, `service`, `repository`, `dto`, `entity`를 필요한 만큼 둔다. 조회만 하는 `organization`에는 전용 엔티티·Repository를 만들지 않는다.
- 구성원은 모두 HnV 소속이므로 `team/`, 팀 테이블, 팀 관리 화면은 만들지 않는다.
- 프로필 아이콘은 서비스별 공통 컴포넌트로 관리하며 외부 URL은 MySQL의 연구원 데이터에 저장한다.
- 관리자 업로드 이미지는 외부 저장소에 보관한다. 서버 로컬 폴더나 Git 저장소에 계속 추가하지 않는다.
- 실제 DB 데이터·비밀번호·스토리지 키·`.env`·빌드 결과는 커밋하지 않는다.

## 4. 브랜치와 GitHub 반영

1. 개발 시작 승인을 받아 C:\hnvWeb에서 원격을 조회했다. 최초 확인 시 원격은 커밋이 없는 상태였다.
2. 기존 .idea/와 별도 lab_prac/는 보존한다. 문서 준비 공간의 .git·.claude·실제 .env는 복사하지 않는다. 사용자가 활용을 요청한 .mcp.json의 Context7 공개 연결 설정은 코드 루트에 반영했다.
3. 검토된 문서를 `docs/api-spec` 브랜치에 반영하고, 공통 초기 구조는 `feat/project-setup`에서 작성한다.
4. 초기 구조가 준비되면 `feat/backend`, `feat/public-site`, `feat/admin`, `assets/images`로 작업을 나눈다.
5. Claude 리뷰 → `develop` 통합 검증 → `main` 배포 순서로 진행한다. 원격에 없는 브랜치는 기준 브랜치를 확인한 뒤 생성한다.
6. GitHub에는 `kimtaehee829/lab_prac`의 해당 작업 브랜치로 업로드한다. `main`에 직접 개발 내용을 덮어쓰지 않는다.

## 5. 이번 검토 항목

- 코드 루트를 `C:\hnvWeb`으로 하고, 하나의 저장소 안에 `frontend/`와 `backend/`를 두는 구조
- 프론트는 Vercel, Spring·MySQL·이미지는 별도 서비스 연결을 기본으로 하는 구조
- 초기 관리자 ID 제안값 `admin`, 초기 비밀번호 확정값 `0000`, 최초 로그인 직후 변경 필수
- 메인에서 연구원 미리보기·연락처·주소 제거
- 구성원 단일 HnV 소속, 팀·인턴·직원 기능 제거
- 숨김 글은 관리자에서 ‘숨김’ 표시와 함께 유지하고, 삭제 글은 관리자 조회에서도 제외
- 연구원별 홈페이지·LinkedIn·Google Scholar·공개 이메일을 입력한 항목만 아이콘으로 표시

사용자의 개발 시작 지시로 코딩·프로젝트 생성 보류는 해제했다. 원격 업로드는 GitHub 인증, 실제 MySQL 연결은 사용자 .env 입력, 운영 배포는 외부 서비스 설정이 준비되어야 검증할 수 있다. 기존 승인을 반복 요청하지 않는다.
