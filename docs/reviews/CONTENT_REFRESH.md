> 최신: 추가 이미지 적용과 Figma 기본 프로필 설정을 완료했습니다. [CONTENT_IMAGE_COMPLETION.md](CONTENT_IMAGE_COMPLETION.md)를 확인합니다. 아래 이미지 미완료 기록은 적용 전 시점의 이력입니다.

# HnV 콘텐츠 개편 — 2026-12-18

## 완료한 웹사이트 변경

- 공개 주소: https://hnv-lab-prac.vercel.app
- 관리자가 로그인한 Orca 브라우저의 관리자 폼에서 등록·삭제·이미지 업로드를 실행했다. 직접 SQL로 콘텐츠를 삽입하거나 비밀번호를 요구·재설정하지 않았다.
- 기존 뉴스 7개, 연구 2개, Taehee Kim 외 연구원 2개를 관리자 화면에서 삭제했다. Taehee Kim의 ID 1, 기존 사진과 외부 링크는 보존했다. 소개와 연구 키워드는 연구실 문체로 정리했다.
- 구성원 총 20명: 교수 1, 박사후 1, 박사 4, 석사 5, 석박사통합 4, 학부 5.
- 연구 테마 5개: Visual Recognition & Scene Understanding, Human-Centered Vision, Multimodal Learning & Vision–Language Models, Reliable & Efficient Deep Learning, Data-Centric & Self-Supervised Vision.
- 뉴스 15개: 2026년 9월 4, 10월 4, 11월 4, 12월 3. 각 글에 관련 연구원 3명과 연구 테마를 연결했다.
- 메인 제목·소개에서 practice와 예시 소개 문구를 제거하고 영어 연구실 소개로 교체했다. 화면 하단 Practice website는 Human and Vision Lab으로 교체했다.
- 원고: docs/content-refresh-20261218.json. 인물은 Taehee Kim 외 가상 예시이며 뉴스도 사용자가 요청한 예시다. 실제 교수·구성원·검증된 행사·논문·수상 실적으로 주장하지 않는다. 확인되지 않은 학력·연락처·외부 프로필은 만들지 않았다.

## 이미지 — 전체 완료 아님

사용자가 지정한 Antigravity가 생성했다. 메인 1개·연구 5개·뉴스 8개, 총 14개를 검수하고 관리자 화면에서 업로드·연결했다. 새 프로필 20개와 뉴스 09~15의 이미지 7개는 Nano Banana RESOURCE_EXHAUSTED/HTTP 429로 생성하지 못했다. 한도 회복 예상은 2026-12-18 13:31 KST로 보고되었으며 실제 회복은 재확인해야 한다. 유료 용량을 구매하거나 다른 생성 서비스로 대체하지 않았다.

현재 People에서 Taehee Kim만 기존 사진을 유지하고 나머지 19명은 기본 이미지다. 뉴스 8개는 새 썸네일이 있으며 나머지 7개는 기본 표시다. 모든 프로필 이미지 제작 요청은 아직 완료되지 않았다. 자산 목록과 생성 방법은 작업 폴더 assets/content-refresh/manifest.json 및 CONTENT_IMAGERY.md에 있다.

## 검증

- 프런트엔드 lint·build 통과. 코드 변경은 공개 푸터 문구와 CSS 클래스명 두 파일에 한정한다.
- 공개 API로 구성원 20명과 역할별 분포, 연구 5개, 뉴스 15개와 월별 4/4/4/3을 확인했다.
- 기존 콘텐츠 제목과 practice·example introduction 등이 공개 콘텐츠 응답에 남지 않았음을 확인했다.
- 현재 연결된 고유 이미지 15개(새 이미지 14개 + 기존 Taehee Kim 사진)의 HTTPS 200·이미지 응답 확인.
- 실제 공개 People 화면에서 카드 20개·6개 역할 제목·가로 넘침 없음·practice 표시 없음 확인.
- 첫 뉴스의 9월 발행, 본문 문단, 참여자 3명, 연구 연결과 대표 이미지를 확인했다. 첫 연구의 문단·참여자 5명·대표 이미지도 확인했다.
- 배포 코드 931c799, Vercel 배포 dpl_BxYVxXBDxwu9MDHcGQWKnx6Ht87y READY. 이후 문서 커밋은 앱 코드에 영향을 주지 않는다.

## Figma

기존 파일 https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg 에 최신 문구·구성원 20명·연구 5개·12월 뉴스 문구를 반영했다. PC와 모바일의 People/Research 목록을 확장하고, 원본 이미지 파일을 대응하는 이미지 영역에 올렸다. 전체 UI를 캡처 이미지로 붙이지 않았으며 편집 가능한 텍스트·프레임·기존 컴포넌트를 유지했다.

기존 이미지 관리 화면은 연구원 순서 변경 화면으로 바꾸고 사이드바의 이미지 관리 항목을 숨겼다. Markdown/미리보기 구조는 글 편집기와 파일·이미지 도구로 수정했다. 프로필 고정 문구, 대체 텍스트 입력, 순서 숫자 입력 등 오래된 안내도 정리했다. 공개 텍스트 DM Sans와 군청색 강조를 확인하고, 메인·뉴스 편집 구성 스크린샷에서 발견한 라이브러리 슬롯 문구와 편집 폭을 수정해 재확인했다.

제한: 정적 와이어프레임이며 새로 추가된 카드·정렬 행의 프로토타입 링크를 전체 재연결하지 않았다. 부족한 프로필·뉴스 이미지 영역은 완료된 사진으로 간주하지 않는다. 사진 작업 완료 후 앱과 Figma를 함께 갱신해야 한다.

## 백업과 이어서 할 일

삭제 전 백업: C:\Users\kimha\hnv-backups\content-refresh-20261218-084414. hnv.sql 36,131 bytes, uploads.zip 3,523,263 bytes / 16 files. 개인 DB 백업은 Git에 올리지 않는다.

남은 이미지 키는 assets/content-refresh/manifest.json의 missingKeys에 있다. 이어서 Antigravity로 27개를 제작하고 관리자 편집 화면의 해당 프로필·뉴스 대표 이미지에 업로드한다. Taehee Kim을 삭제하거나 다시 만들지 않는다. 업로드 후 기본 이미지가 남지 않는지 확인하고 Figma 이미지 영역도 갱신한다. 현재 사용자 비밀번호는 저장·출력하지 않았고, 로그인 세션이 만료되면 사용자에게 브라우저에서 로그인만 요청한다.
