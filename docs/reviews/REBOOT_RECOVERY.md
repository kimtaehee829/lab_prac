# PC 재부팅 후 서비스 복구 — 2026-12-18

MySQL80은 실행 중이었지만 Spring18080/18082·Vite5173·Cloudflare 터널은 재부팅으로 종료되어 있었다. 시작 스크립트가 새 터널을 실행한 뒤 IO.File.ReadAllText로 활성 로그를 읽다가 파일 공유 충돌로 중단되었다. 파일을 공유해서 읽는 Get-Content -Raw로 변경했다.

생성된 터널을 재사용해 외부 API PID16260, 로컬 API PID10932, Vite PID7068을 숨김 창으로 복구했다. 터널 PID15124, 새 주소 https://die-relates-zero-martha.trycloudflare.com . 실행 상태는 backend/build/free-deployment/state.json에 기록했다. 기존 DB·계정·파일을 보존했다.

Vercel Production BACKEND_URL을 새 터널 origin으로 갱신하고 main을 배포했다. 배포 dpl_2K41A1AsPrcqpBxoggZ78ULgcq1f READY. 공개 주소 https://hnv-lab-prac.vercel.app 유지.

검증: 로컬18080/18082/5173 공개 home200. 외부 구성원20·연구5·뉴스15 조회200, 각 대표 이미지200. 변경한 start.ps1 구문 검사 통과 및 실행 중 상태 재사용 확인. 자동 시작 등록은 하지 않았다. 재부팅 후에는 서버 재시작과 새 터널 주소에 따른 Vercel 환경변수 갱신·재배포가 필요하다.
