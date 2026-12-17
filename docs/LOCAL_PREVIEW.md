# 실행 중인 로컬 연습 미리보기

최신 V5 적용(2026-12-18): 사용자 승인·전체DB 백업 후 이미지 주소 파생 방식을 적용했다. API PID15868(18080), Vite PID38616(5173). 기존 계정·콘텐츠·첨부 유지 확인, 공개 이미지11개 다운로드 성공. 백업/검증/로그 상세는 reviews/V5_LOCAL_ROLLOUT.md. 아래 이전 실행 기록보다 이 정보가 우선한다.

최신 실행(2026-12-18 06:48): 문서 파일 첨부 반영. 백엔드 Java PID 25632(C:\hnvWeb\backend, 18080), 프론트 Vite PID 38616(5173, 06:54 재시작, BACKEND_URL=http://127.0.0.1:18080)이다. 이전 Vite가 지운 파일을 계속 불러와 빈 화면이 되면 Vite를 다시 켠다. 로컬 MySQL hnv에 V4를 적용했으며 적용 전 백업은 사용자 폴더의 hnv-backups에 있다. 첨부 파일은 backend/var/attachments에 저장한다. 로그 build/local-preview/attachments-064808.*.log. 아래 이전 PID보다 이 정보가 우선한다.

최신 브랜드·편집 반영(2026-12-18): backendJavaPID4088/frontendLauncherPID37544. 제공 로고·군청색·이미지크기조절·역할별관리 반영.5173 주소와 실제MySQL·변경한 비밀번호 유지. logs polish-*.log. 아래 이전PID보다 이 정보가 우선하며 종료 전 실제소유자를 확인한다. 상세 reviews/ADMIN_POLISH_INTEGRATION.md.

최신 실행(2026-12-18): 관리자 후속 개선 반영. 백엔드 Java PID20200, 프론트 실행기 PID30004. 주소·MySQL DB·사용자가 변경한 비밀번호는 그대로다. 본문 도구의 이미지 버튼으로 커서 위치에 사진을 넣는다. 실행 로그 followup-*.log. 아래 이전 PID보다 이 정보가 우선하며 실제 종료 시 현재 포트 소유자를 확인한다. 상세 검증: reviews/ADMIN_EDITOR_FOLLOWUP_INTEGRATION.md.

2026-12-18 관리자 편집 개선 코드를 로컬 MySQL에 연결했다. 화면 안 업로드·서식 편집기·자동 썸네일·목록 순서 변경이 반영됐다. 최신 실행 정보는 reviews/ADMIN_USABILITY_INTEGRATION.md를 따른다.

- 공개 사이트: http://127.0.0.1:5173
- 관리자: http://127.0.0.1:5173/admin
- API: 127.0.0.1:18080, 로컬 MySQL의 hnv DB 사용

이 미리보기는 실제 Spring API와 연결된다. 입력하면 로컬 MySQL hnv DB에 저장된다. 이전 H2의 예시 뉴스·연구원은 옮기지 않았다. 운영 배포가 아니며 PC에서 서버 프로세스가 종료되면 주소에 접속할 수 없다.

계정 ID는 admin이다. 사용자가 변경한 비밀번호를 그대로 사용한다. V3 적용 전후 계정 데이터가 같음을 확인했다. 이전 H2 검증 계정 비밀번호는 이 DB에 적용되지 않는다.

백엔드는 Java PID 24896, 프론트 실행기는 PID 200으로 시작했다. 로그 backend/build/local-preview/usability-*.log, 이미지 backend/var/media. 종료 시 현재 포트 소유자와 명령을 다시 확인한다. MySQL80 서비스와 데이터를 보존했다. 로컬 프로필에서 포트18080과 이미지 URL을 지정했으며 일반 기본 포트는8080이다.

일반 로컬 MySQL 실행은 [DEPLOYMENT.md](DEPLOYMENT.md)와 [백엔드 README](../backend/README.md)를 따른다. Vite 개발 서버의 BACKEND_URL은 이 검증 실행에서만 18080으로 지정했다. 일반 개발의 기본 대상은 8080이다.
