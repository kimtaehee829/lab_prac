# Claude — 통합 백엔드 최종 코드 리뷰

사용자가 요청한 Codex 주 개발·Claude 코드 리뷰·Gemini/Antigravity 자산 분업의 최종 백엔드 리뷰다. 코드 작성은 완료되었다. 검토 대상은 implementation/backend/의 프로덕션 소스·마이그레이션·설정·Dockerfile, 관련 테스트와 docs/reviews/BACKEND_IMPLEMENTATION.md 및 INTEGRATION_CHECK.md다. 실제 반영 루트 C:\hnvWeb\backend는 같은 코드이며 Codex가 통합한다. 소스 파일은 이 리뷰 동안 변경하지 않는다. 프론트의 요청 계약도 implementation/frontend/src/lib/types.ts 및 lib/api.ts와 대조할 수 있다.

실제 C:\hnvWeb에서 Java21/Gradle9.4.1로 test bootJar가 통과했고 백엔드19건(HTTP15/경계3/bootstrap1), 프론트46건이 통과했다. 부모가 전용 H2 검증 서버를 실행하여 실제 Vite프록시→Spring 로그인/CSRF/초기비밀번호변경/인원·테마·뉴스 저장/숨김·삭제/비공개이메일 제외와 실제 브라우저 폼 작성→공개→숨김→공개404를 검증했다. 이런 확인을 근거 없이 다시 전체 실행하지 않는다. 특정 버그를 의심하면 최소 재현이 필요한 경우만 테스트하고 근거를 적는다.

핵심 검토: 인증되지 않은 직접 요청과 필수 비밀번호 변경 우회, credentialVersion과 세션/CSRF 회전·만료 처리, API 메서드·기본거부·JSON오류 상태, 숨김/삭제·비공개이메일·연결정보의 공개 유출, 쓰기 DTO와 서버 검증의 불일치, 동시 수정·삭제/이미지 참조 경쟁, 저장소 정리 작업과 실패 시 데이터 손실·원본고아파일, 파일타입/차원/경로 검증, MySQL과 H2 SQL/매핑의 명백한 호환성 문제, 비웹초기화가 정상시작때 admin/0000으로 덮어쓰지 않는지. 원격 서비스는 아직 미설정이다. 실제 MySQL/S3/Docker/Vercel 검증이 안 된 사실은 이미 알고 있으므로 그 자체를 새 버그로 나열하지 않는다.

이 사이트는 소규모 연습용이다. Java쪽 필터/페이지 처리의 확장성, password recovery CLI 미포함, eager JDBC row삭제 대신 credentialVersion 차단은 이미 기록된 한계다. 이를 새 기능 요구나 차단 문제로 만들지 않는다. 스타일 선호·과도한 추정 위험·전면 리팩터링보다 코드에서 증명 가능한 실제 문제를 우선한다. 필요하면 승인된 Context7을 문서 확인에 활용하고 사용 여부를 사실대로 기록한다.

수정 가능 파일은 docs/reviews/CLAUDE_BACKEND_REVIEW.md 한 개뿐이다. 코드·프론트·기존문서·C:\hnvWeb·Git 브랜치·원격·실행중인 검증DB/브라우저 데이터를 수정하지 않는다. 자격 증명을 탐색하거나 .env를 읽지 않는다. 결과는 중요도 / 파일·위치 / 구체적 재현 조건과 영향 / 수정 제안 형식이다. 근거 없는 결함을 만들어 내지 말고, 차단할 문제가 없으면 없다고 명시한다. 확인하지 않은 외부 환경을 검증했다고 하지 않는다.

보고 후 Orca worker_done으로 결과를 전달한다. 명령 경로는 C:\Users\kimha\AppData\Local\Programs\orca\resources\bin\orca.exe 이며 현재 프로세스 PATH에는 반영되지 않았을 수 있다.
Placement: this machine (local), the user named this Windows project path.
