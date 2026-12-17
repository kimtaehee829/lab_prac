# HnV 무료 연습 배포

2026-12-18 기준 공개 주소: https://hnv-lab-prac.vercel.app
관리자 로그인: https://hnv-lab-prac.vercel.app/admin/login

Vercel Hobby에서 프런트엔드를 제공하고, 현재 Windows PC에서 Spring API·MySQL·업로드 파일을 운영합니다. Cloudflare Quick Tunnel이 별도 API(18082)를 HTTPS로 연결합니다. 유료 리소스, Pro 체험, 클라우드 DB·스토리지는 생성하지 않았습니다. 기존 로컬 API(18080)와 Vite(5173)는 유지했습니다.

## 실행과 재시작

PC·MySQL·Spring·터널이 실행 중이어야 데이터가 표시됩니다. PC를 종료하면 API를 사용하는 기능은 작동하지 않습니다. Quick Tunnel은 개발용 임시 주소이며 가동시간을 보장하지 않습니다.

C:\hnvWeb에서 다음 명령을 사용합니다.

```powershell
powershell -NoProfile -File .\deploy\free\start.ps1
powershell -NoProfile -File .\deploy\free\stop.ps1
```

start는 정상 실행 중인 기록을 재사용합니다. stop은 기록한 전용 API·터널 프로세스만 확인 후 종료하며 MySQL·로컬 API·Vite·데이터는 삭제하지 않습니다. 실행 조건과 도구 경로는 deploy/free/README.md를 확인합니다.

터널을 다시 시작하여 주소가 바뀌면 Vercel 프로젝트 hnv-lab-prac의 Production 환경변수 BACKEND_URL을 새 HTTPS origin으로 바꾸고 재배포해야 합니다. 실행 상태와 주소는 backend/build/free-deployment/state.json에 있습니다. 로그와 상태 파일은 Git에서 제외합니다.

## 배포 설정

- GitHub: kimtaehee829/lab_prac, Vercel Hobby 팀: taehee13.
- Root Directory: frontend, Framework: Vite, Build: npm run build, Output: dist.
- frontend/vercel.mjs에서 공식 @vercel/config의 deploymentEnv·routes.rewrite를 사용해 API origin을 라우팅 환경변수로 참조합니다. /api 경로 다음에 SPA fallback을 적용합니다.
- Production은 BACKEND_URL을 사용합니다. Preview는 별도 PREVIEW_BACKEND_URL이 필요하며 운영 API로 자동 연결하지 않습니다. 현재 Preview 배포는 비활성화했습니다.
- DB 비밀번호와 루트 .env는 PC에만 두며 Vercel·GitHub에 업로드하지 않습니다. MySQL 포트를 공개하지 않습니다.
- 기존 관리자 ID와 변경한 비밀번호를 그대로 사용합니다. 초기화하지 않았습니다. 외부 API는 Secure·HttpOnly·SameSite=Lax의 __Host-HNVSESSION 쿠키를 사용합니다.

## 실제 확인 결과

배포 dpl_54RKtf2DmvfqbgynsKDVL4HYU61k가 READY이며 공개 도메인에서 확인했습니다. 배포 코드 기준은 기능 브랜치 feat/free-practice-deployment의 114a3d8입니다. 문서 후속 커밋은 배포 코드에 영향을 주지 않습니다. main 반영은 PR 병합으로 진행합니다.

- /, /news, /people, /research, /admin/login 직접 접속 200.
- 공개 API 정상 및 Cache-Control: no-store 확인.
- 공개 이미지 11개 정상, 첨부파일 3개 다운로드 및 로컬 원본과 SHA256 일치.
- 보안 세션 쿠키 속성 확인, 비로그인 관리자 API 401, 존재하지 않는 첨부파일 404.
- 비로그인 20 MiB 파일 요청도 401. 이는 인증된 대용량 업로드 성공을 증명하지 않습니다.
- 프런트엔드 lint·123개 테스트·build 통과, npm audit 취약점 0건.

남은 수동 확인: 실제 관리자 계정으로 로그인하여 이미지와 사무 문서 업로드, 저장, 공개 화면 다운로드를 확인합니다. 현재 비밀번호는 사용자만 알고 있으므로 자동 검증을 위해 요구하거나 재설정하지 않았습니다. 실제 경로에서 업로드 제한이 발견되면 무료 구성 내에서 조정하며 유료 플랜으로 자동 전환하지 않습니다.

## 공식 참고

- https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/
- https://vercel.com/docs/plans/hobby
- https://vercel.com/docs/project-configuration/vercel-ts
