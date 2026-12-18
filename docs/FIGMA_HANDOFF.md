> 최신 갱신 (2026-12-18): 공개 영어 문구, 구성원 20명(6개 역할), 연구 5개, 월별 뉴스 15개와 현재 편집기 구조를 반영했습니다. 이미지 관리 화면은 연구원 순서 변경(6:802)으로 교체했습니다. 새 프로필 20개·뉴스 이미지 7개는 Antigravity 생성 한도로 미완료이며, 새 카드의 프로토타입 링크 전체를 재연결하지 않았습니다. 세부 내용은 [콘텐츠 개편 기록](reviews/CONTENT_REFRESH.md)을 확인합니다. 이전 제작일·보류 상태·검증 수치보다 이 기록이 우선합니다.

# HnV 와이어프레임 전달

제작일: 2026-12-17 · 편집 가능한 회색조 초안 · 이후 사용자 승인으로 앱 개발 시작

[Figma 파일 열기](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=5-2)

## 데스크톱 앱에서 열기

이 파일은 웹과 Figma 데스크톱 앱에서 같은 원본을 사용하므로 별도 변환이나 가져오기가 필요 없다. 앱에서도 웹과 동일한 Figma 계정으로 로그인한다.

1. 위 파일 링크를 연다.
2. Figma 왼쪽 위 Main menu → **Open in desktop app**을 선택한다.
3. 앞으로 링크를 앱에서 열려면 Main menu → Preferences → **Open links in desktop app**을 켠다.

[Figma 공식 안내](https://help.figma.com/hc/en-us/articles/360039824334-Open-links-in-the-desktop-app). 실제로 이 PC의 앱에 파일이 열린 상태까지 확인한 것은 아니다.

## 주요 화면 바로가기

| 구분 | 바로가기 |
| --- | --- |
| 작업 안내 | [범위·흐름](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=11-2), [컴포넌트 견본](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=4-368), [전달 노트](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=11-22) |
| 공개 PC | [메인](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=5-2), [뉴스 목록](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=5-187), [People](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=5-267), [연구 테마](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=5-396) |
| 관리자 인증 | [로그인](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=6-2), [필수 비밀번호 변경](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=6-28), [재로그인](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=6-58) |
| 콘텐츠 관리 | [관리자 홈](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=6-82), [뉴스 관리](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=6-251), [숨김 글 편집](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=9-397), [연구원 편집](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=6-448) |
| 메인·이미지 관리 | [메인 편집](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=6-734), [메인 미리보기](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=9-470), [연구원 순서 변경](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=6-802) |
| 모바일 | [메인](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=8-2), [People](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=8-162), [관리자 뉴스 편집](https://www.figma.com/design/4ERukp34Fii6MuE5xIDAxg?node-id=8-217) |

## 디자이너 수정 방법

1. `00 Brief & Flow`에서 요구사항을 확인한 뒤 원하는 화면 프레임을 연다.
2. 문구는 텍스트 레이어, 사진은 회색 이미지 영역을 선택해 바꾼다. 사진·인명·소식·세부 연구 주제는 예시다.
3. 공통 색상·간격은 `HnV / Wireframe` 변수, 서체는 로컬 텍스트 스타일에서 수정한다. 기본 서체는 Noto Sans KR이며 라이브러리 컨트롤에는 Inter를 사용했다.
4. 뉴스·연구원 카드와 상태 배지는 `01 Components`의 원본에서 수정한다. 인스턴스의 문구 속성과 이메일 표시 여부도 변경할 수 있다. 버튼·입력 필드·테마 카드는 Simple Design System 인스턴스이므로 오버라이드하거나 편집 가능한 로컬 컴포넌트로 교체한다.
5. Auto Layout의 간격·패딩·방향과 프레임 폭으로 배치를 조정한다. 현재 PC 1440px, 모바일 390px은 작업 기준이다.
6. 화면 프레임을 선택하고 Present/프로토타입 미리보기에서 클릭 이동을 확인한다. 공개·관리자·모바일은 각각의 페이지 안에서 연결했다.

Google Scholar는 `GS` 임시 문자 표기다. 홈페이지·LinkedIn·메일은 벡터 아이콘이며 최종 브랜드 아이콘과 실제 사진은 교체·사용 조건 확인이 필요하다. 링크가 없는 항목을 숨기는 예시도 연구원 카드에 두었다.

## 유지할 기능 요구사항

- 메인에는 연구원 미리보기·연락처·주소를 하단 포함해 넣지 않는다.
- 전원 HnV 소속이며 팀·인턴·직원 분류는 두지 않는다.
- 숨김 글은 관리자에서 숨김 표시와 함께 조회·편집하고, 삭제 글은 관리자에서도 표시하지 않는다.
- 초기 비밀번호 `0000` 로그인 직후 변경을 강제한다. 변경 전 관리자 데이터 조회·수정을 서버에서도 제한하고, 변경 후 재로그인한다. 초기 ID `admin`은 제안값이다.

## 범위와 확인 결과

공개 PC 7개·관리자 PC 14개·모바일 7개와 삭제 확인 창을 제작했다. 클릭 연결 178개를 읽어 검증했으며 대표 화면을 시각적으로 확인했다. 전체 화면의 가로 넘침·폭 없는 텍스트·그림자 효과 검사도 통과했다. 저장 버전은 `HnV wireframes v1 — designer handoff`다.

프로토타입은 화면 이동용이다. 입력·로그인·저장·검색·필터·업로드·삭제는 실행되지 않고, 메인 미리보기도 입력값과 동기화되지 않는 구조 예시다. 모든 오류 상태와 모든 PC 화면의 모바일 버전까지 제작한 것은 아니다. 앱 동작은 [기능 명세](FEATURE_SPEC.md)와 [API 명세](API_SPEC.md)를 기준으로 구현한다.

디자이너 편집 권한은 사용자가 Figma Share에서 부여한다. 공유 범위는 변경하지 않았다. 와이어프레임 검토 후 사용자가 개발 시작을 지시해 앱 구현은 진행 중이다. 실제 업로드·배포 여부는 [구현 상태](IMPLEMENTATION_STATUS.md)를 따른다.
