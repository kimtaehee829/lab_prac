# Claude — 프론트 코드 리뷰

이전 초기 명세 리뷰에 이어 실제 작성된 프론트 코드를 검토한다. 사용자 승인은 완료되었다. 검토 대상은 현재 공유 작업 공간 implementation/frontend/ 전체와 C:\hnvWeb\frontend\package.json·tsconfig 관련 설정이다. 현재 실제 반영 코드는 C:\hnvWeb\frontend/에 있고, implementation은 동기화 원본이다. 첫 프로덕션 빌드는 통과했고 oxlint 실행은 Windows Application Control이 네이티브 바인딩을 차단해 실패했다. Codex가 JS 기반 ESLint로 바꿀 예정이다. backend는 별도 Codex 작업이 구현하므로 프론트 API 계약과 보안 가정을 함께 점검한다.

다음 문서도 참고한다: docs/DEVELOPMENT_DECISIONS.md, API_SPEC.md, FEATURE_SPEC.md, reviews/CLAUDE_INITIAL_REVIEW.md. .mcp.json의 승인된 Context7을 사용할 수 있으면 프레임워크 API 근거 확인에 활용한다. 호출 실패 시 대체 공식 문서를 확인하고 도구 사용을 허위로 보고하지 않는다.

중점: React Router 경로와 관리자 가드, 로그인/CSRF/세션 만료, 초기 비밀번호 변경 흐름, 목록·폼 CRUD/상태전환 실패 처리, 편집 충돌과 입력 보존, 공개 비공개 데이터, raw HTML/링크/이미지 Markdown 처리, 프로필 URL 보안과 아이콘 접근성, 메인 제외 항목, 모바일 레이아웃, 영어 공개/한국어 관리자 문구. 저장/새 글 성공 뒤 UI 상태나 이동에서 데이터가 사라지는 문제, React useEffect 의존성으로 인한 재설정도 점검한다. 단순 스타일 선호나 추정 위험보다 재현 가능한 구체적 문제를 우선한다.

수정 가능 파일은 docs/reviews/CLAUDE_FRONTEND_REVIEW.md 한 개뿐이다. 코드는 직접 수정하지 말고 중요도/파일·위치/구체적 재현/수정 제안을 작성한다. 테스트나 브라우저를 실행하지 않았다면 실제 검증했다고 표현하지 않는다. Git 브랜치·C:\hnvWeb·다른 작업 파일·비밀값을 건드리지 않는다. 실제 review가 끝나면 중요한 발견과 남은 검증을 Orca worker_done으로 전달한다.
Placement: this machine (local), the user named this Windows project path.
