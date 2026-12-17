# 비용 없는 연습 배포 준비

2026-12-18 · 사용자 제약: 돈을 지불하지 않는다. 유료 플랜·무료 체험 후 유료 전환·사용량 초과 종량제는 선택하지 않는다. 현재 과금 가능한 리소스는 만들지 않았다. 앞선 Cloud Run/R2 준비는 채택되지 않았고 작업자로 배정되지 않았다.

## 현재 기능을 유지하는 후보

Vercel Hobby에 프론트만 배포하고, Spring/MySQL/업로드 파일은 현재 PC에서 실행한다. Cloudflare Quick Tunnel로 Spring의 HTTPS 주소를 만들고 Vercel 외부 rewrite로 API를 전달한다. 별도 DB나 저장소 계정·도메인 구매가 필요하지 않다. 이 경로는 PC가 켜져 있고 서버·터널이 동작할 때만 API를 사용할 수 있다. PC를 꺼도 접속해야 하는지는 사용자 답변 대기다.

Quick Tunnel은 개발/테스트용이며 계정·도메인 없이 임시URL을 제공한다. 터널을 다시 시작하면 주소가 바뀌므로 Vercel 환경변수와 배포를 갱신해야 한다. 가동시간 보장은 없다. Vercel Hobby는 무료이며 한도를 넘으면 일반적으로 이용이 중지된다. 실제 연구실 상시 운영으로 전환할 때는 플랜의 용도와 운영조건을 다시 확인한다.

## 실제 적용 전 준비할 것

1. PC 가동 조건을 사용자에게 확인한다. 기존 DB·계정·파일은 보존한다.
2. 공식 cloudflared를 설치하고 현재API만 터널링한다. MySQL 포트를 공개하지 않는다. 유료 플랜·체험을 활성화하지 않는다.
3. 외부HTTPS에서 세션쿠키 Secure/HttpOnly, CSRF, 로그아웃과 비밀번호 변경 무효화를 확인한다. PC의 local프로필은 개발용이므로 외부접속에 필요한 쿠키설정은 별도로 지정한다.
4. 이미지URL은 브라우저에서 열 수 있는 HTTPS로 파생하거나 /media 프록시를 추가한다. 현재127.0.0.1 이미지주소를 외부 배포에 그대로 쓰면 안 된다.
5. Vercel Hobby 프로젝트에 GitHub 저장소를 연결하고 Root Directory=frontend, Vite, dist 설정. 실제 터널주소를 BACKEND_URL에 넣는다. 무료플랜을 선택하고 Pro체험/유료애드온은 선택하지 않는다. Preview는 운영PC API로 자동 대체하지 않는다.
6. 실제외부주소에서 로그인/이미지5MiB/첨부20MiB 업로드·다운로드와 비공개문서404를 검증한다. 외부rewrites는 Vercel Function과 다르므로 Function용 본문제한 설명만으로 통과를 가정하지 않는다. 실패하면 무료경로에서 가능한 대안을 검토하고, 유료플랜으로 자동전환하지 않는다.
7. 공개주소와 종료/재시작 절차를 기록한다. 백업과 업로드파일은 PC의 기존보관위치를 유지한다.

## PC를 끄는 구성이 필요한 경우

무료 Spring호스팅·MySQL호환DB·파일저장소를 별도로 정해야 한다. 현재 Java/API와 최대2,500만화소 이미지처리에는 약1GB이상의 메모리를 계획했으므로512MB무료인스턴스에 그대로 배포한다고 보장하지 않는다. 무료DB/저장소의휴면·용량제한과MySQL호환성, 호스팅의외부DB포트허용을 실제로확인해야 한다. 계정/서비스선택 전 원격리소스 생성이나 데이터이전을 하지 않는다.

## 공식 확인 근거

- https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/ : 계정·도메인 불필요, 임시주소, 재시작시주소변경, 개발용/가동시간비보장.
- https://vercel.com/docs/plans/hobby : 무료플랜과 한도초과시중지정책.
- https://render.com/pricing : 무료인스턴스512MB.
- https://render.com/docs/free : 유휴중지와 로컬파일유실, 무료DB기간제한.

사용자가 PC 가동 조건을 승인했다. 공식cloudflared2026.12.2를 검증·설치하고 Quick Tunnel과18082의별도API를 시작했다. HTTPS공개홈200과Secure/HttpOnly/SameSiteLax쿠키를 확인했다. 기존18080/5173과DB·파일은 유지한다. Vercel로그인과Hobby플랜확인 완료; GitHub로그인연결이 없어 프로젝트연동400으로 거절됐고, 프로젝트·사이트배포는 아직없다. 사용자GitHub연결대기. deploy/free에 재시작·종료스크립트와절차를 준비했다.
