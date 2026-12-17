# HnV 실행·배포 준비

## 최신: 비용 없는 연습 배포 (2026-12-18)

사용자는 비용지불 없이 PC가켜져있을때만 접속하는 구성을 승인했다. Vercel Hobby→무료Quick Tunnel→PC의Spring18082→기존MySQL/파일을 사용한다. Cloud Run/R2·유료플랜·Pro체험은 채택하지 않는다. 아래 GitHub미인증 등 이전기록보다 이항목이 우선한다.

- GitHub main/V5 머지와자동검증완료, gh/Vercel로그인완료. Vercel팀taehee13의Hobby확인. 기존portfolio프로젝트는수정하지않았다.
- 공식cloudflared설치/SHA256확인과별도API시작완료. 외부HTTPS공개홈200,Secure/HttpOnly/SameSiteLax쿠키확인. 계정초기화없음.
- Vercel계정의GitHub연결이없어프로젝트생성·연동이400으로거절됐다. 사용자GitHub연결대기이며Vercel사이트는아직없다.
- 연결후프로젝트hnv-lab-prac,레포kimtaehee829/lab_prac,RootDirectory frontend,Vite,npm run build,dist. Production BACKEND_URL은backend/build/free-deployment/state.json의현재tunnelUrl. Preview는생성하지않으며운영API로자동대체하지않는다. DB비밀번호/.env를Vercel에올리지않는다.
- 실제배포후공개/SPA/이미지/로그인CSRF/添付20MiB/비공개404검증이필요하다. 외부rewrite제한은실제경로에서확인하고실패시유료로전환하지않는다.
- 실행·종료는deploy/free/start.ps1과stop.ps1. 기존5173/18080은계속사용한다. 터널재시작시주소가바뀌면Vercel환경변수수정·재배포가필요하다. 자세한설명NO_COST_DEPLOYMENT.md와deploy/free/README.md.

아래는 이전 배포 후보·설정의 기록이다.

실제 앱·Git 루트는 `C:\hnvWeb`이다. 현재 외부 서비스 배포는 하지 않았다. 최신 구현 상태는 IMPLEMENTATION_STATUS.md, backend의 실행·초기 계정 설정은 후속 구현 보고서를 함께 확인한다.

## 로컬 MySQL

실행 중인 MySQL80 서비스를 사용할 수 있다. `.env.example`을 루트 `.env`로 복사하고 DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD를 입력한다. `.env`는 커밋하지 않는다. 전용 DB/사용자를 권장하며 기존 데이터베이스와 비밀번호를 자동으로 변경하지 않는다. DB 생성·접속 정보 설정 후 실제 MySQL에서 마이그레이션·로그인·저장을 확인해야 한다. H2 통합 테스트 성공은 이 검증을 대신하지 않는다.

## GitHub 업로드

대상은 `kimtaehee829/lab_prac`이다. 현재 연결 앱으로 저장소 조회는 되지만 Contents 쓰기는 403이며 로컬 Git도 아직 인증되지 않았다. 로컬 커밋은 보존되어 있다. 사용자 PowerShell에서 다음을 실행한다.

```powershell
gh auth login --hostname github.com --git-protocol https --web
gh auth setup-git
```

토큰·비밀번호는 채팅이나 소스 파일에 붙여 넣지 않는다. 로그인 후 Codex가 원격을 다시 확인하고 기능 브랜치를 업로드한다. 사용자나 외부 도구가 만든 `C:\hnvWeb\lab_prac\`는 수정하지 않았다. 업로드 루트는 `C:\hnvWeb` 자체다.

## Vercel 프론트

1. GitHub 업로드 후 Vercel에서 해당 저장소를 연결한다.
2. Root Directory는 `frontend`, Framework는 Vite, Build Command는 `npm run build`, Output Directory는 `dist`다.
3. Production에는 BACKEND_URL, Preview에는 PREVIEW_BACKEND_URL을 각각 설정한다. 값은 외부 Spring 서버의 HTTPS origin이며 경로·쿼리·비밀번호를 넣지 않는다. 예시는 `https://api.example.com`이다.
4. `frontend/vercel.mjs`가 배포 때 환경별 API 프록시를 만든다. Preview에 별도 주소가 없으면 운영 API로 대체하지 않고 배포 설정 오류로 중단한다. 로컬 Vite는 vite.config.ts에서 HTTP 8080 프록시를 사용하므로 Vercel 환경변수가 필요 없다.
5. `/api/...`는 Spring에 전달하고 나머지 웹 경로는 SPA로 처리한다. `/admin/news/123` 등 직접 접속·새로고침도 확인한다.

vercel.mjs는 [Vercel 공식 프로그램 설정](https://vercel.com/docs/project-configuration/vercel-ts)의 지원 형식이다. 아직 실제 Vercel에 배포해 쿠키 전달·경로·업로드 크기를 측정하지 않았다.

## Spring·스토리지 운영 연결

API 서버·운영 MySQL·외부 이미지 저장소의 사업자와 실제 접속 정보는 미정이다. 해당 서비스가 준비되면 backend Dockerfile 또는 bootJar로 배포하고, 운영 프로필에서 외부 저장소를 설정한다. 로컬 이미지 디스크는 개발 전용이며 운영 영구 저장소로 사용하지 않는다.

초기 계정은 서버 운영용 명시적 초기화 명령으로만 만든다. 외부 접근이 차단된 상태에서 초기 비밀번호 `0000`을 변경하고, 변경 필수 상태 해제를 확인한 뒤 공개한다. 재배포 때 초기 계정이나 비밀번호를 재생성하지 않는다.

운영 환경에서 확인할 항목은 로그인·CSRF·세션 쿠키 저장/만료·비밀번호 변경 후 모든 이전 세션 차단·인증 응답 비캐싱·이미지 업로드(5 MiB)·재배포 후 데이터/이미지 유지다. Preview의 계정·DB·스토리지는 운영과 분리한다.
