# Claude — 초기 명세 리뷰 및 검수 기준

사용자가 Codex·Claude·Gemini 분업으로 개발 시작을 승인했다. 이전 문서의 코딩 보류 문구는 이 승인 이전 상태다. 실제 코드 루트는 `C:\hnvWeb`, 대상 GitHub는 `kimtaehee829/lab_prac`이다. 현재 작업 공간에는 명세만 있고 앱 코드는 아직 없다. 이번 작업은 구현 전에 할 수 있는 독립 리뷰이며 코드 리뷰를 완료했다고 표현하지 않는다.

`docs/FEATURE_SPEC.md`, `docs/API_SPEC.md`, `docs/PROJECT_STRUCTURE.md`, `docs/FIGMA_HANDOFF.md`, `AGENT_ROLES.md`를 읽고 구현을 막는 모순과 보안·데이터 공개·API 계약의 중요한 위험을 검토한다. 공개 화면은 영어, 관리자 UI는 한국어를 기본 방향으로 하되 다국어 CMS는 아직 범위에 넣지 않는다.

유지할 조건: 메인에 연구원 미리보기·연락처·주소 없음. 모두 HnV 소속이며 팀·인턴·직원 없음. LinkedIn/Google Scholar/홈페이지/공개 이메일은 값이 있을 때만 아이콘 표시. 숨김 뉴스는 관리자에게 보이고 삭제 뉴스는 관리자에게도 안 보임. ID/초기 비밀번호 0000 로그인 후 변경 강제, 변경 전 관리 API 서버 차단, 변경 후 모든 세션 무효화. 과한 그림자 없음.

수정 가능 파일은 `docs/reviews/CLAUDE_INITIAL_REVIEW.md`와 `docs/reviews/ACCEPTANCE_CHECKLIST.md` 두 개뿐이다. 리뷰는 중요도 / 문서 위치 / 구체적 문제 / 수정 제안 형식으로 작성한다. 검수 목록은 실제 향후 통합 테스트와 수동 확인의 구체적인 입력·예상 결과를 담는다. 앱 코드, 기존 명세, .mcp.json, Git 브랜치를 수정하지 않는다. 비밀값을 읽거나 출력하지 않는다. 지금 존재하지 않는 코드·테스트를 검증했다고 하지 않는다. 사소한 추정 위험보다 구현에 직접 도움이 되는 문제를 우선한다.

완료 근거: 산출물 경로, 중요한 발견과 권고, 실제로 확인한 자료 및 아직 확인 못 한 항목을 보고한다. 파일 작성 또는 작업 실패는 성공으로 보고하지 않는다. 완료 시 Orca worker_done 절차로 코디네이터에게 전달한다.
Placement: this machine (local), the user named this Windows project path.
