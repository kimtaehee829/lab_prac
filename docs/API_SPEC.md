# HnV REST API 설계

## 문서 파일 첨부 계약 (2026-12-18, 아래 계약보다 우선)

| 메서드 | 경로 | 기능 |
| --- | --- | --- |
| POST | `/api/v1/admin/attachments` | multipart `file` 하나를 업로드하고 `201`과 첨부 정보를 반환 |
| GET | `/api/v1/admin/attachments/{id}/download` | 관리자 내려받기. 로그인과 비밀번호 변경 완료 필요 |
| GET | `/api/v1/public/attachments/{id}/download` | 방문자 내려받기. 공개된 글에 연결된 파일만 |

- 첨부 정보는 `{id, fileName, sizeBytes, contentType, downloadUrl, version}`이다.
- 파일당 20 MiB 이하. 형식: pdf, doc, docx, hwp, hwpx, xls, xlsx, csv, ppt, pptx, txt, odt, ods, odp. 서버가 확장자와 실제 파일 구조를 함께 확인한다. 크기 초과는 `413`, 형식 불일치는 `400`이다. 이미지 5 MiB 제한은 그대로다.
- 뉴스·테마 입력에 선택 항목 `attachmentIds`(string[])를 추가한다. 순서대로 저장하며 중복·없는 ID는 `400`이다. PUT에서 생략하면 기존 연결을 유지하고 `[]`는 모두 해제한다. POST에서 생략하면 빈 목록이다.
- 뉴스·테마 상세 응답에 `attachments` 배열을 추가한다. `downloadUrl`은 관리자 응답이면 관리자 주소, 공개 응답이면 공개 주소다. 목록 응답에는 넣지 않는다.
- 공개 내려받기는 공개 뉴스나 공개 테마가 하나라도 그 파일을 쓸 때만 된다. 초안·숨김·삭제·미연결·없는 ID는 모두 `404`다. HEAD에도 같은 규칙을 적용한다.
- 응답은 `Content-Disposition: attachment`, `X-Content-Type-Options: nosniff`, `Cache-Control: no-store`다. 저장소의 직접 주소는 노출하지 않는다.
- 연결을 해제해도 파일은 지우지 않는다. 첨부 목록·삭제 API는 없다.
- DB는 V4에서 `attachment`, `news_attachment`, `theme_attachment` 테이블을 추가한다. 근거: reviews/DOCUMENT_ATTACHMENTS_INTEGRATION.md

## 참여자·이미지 크기 최신 계약 (2026-12-18)

뉴스·테마 memberIds의100명 제한을 제거한다. 기존 유효성·중복·비공개 노출·동시성 검사는 유지한다. 관리 이미지 img에 선택적 width 속성을 허용하며80~1600 정수픽셀만 저장한다. 생략하면 기본크기로 복귀하고 잘못된 값은400이다. height와 CSS는 저장하지 않으며 기존 관리미디어ID 검증과 정식URL 치환은 유지한다. DB 변경은 없다. 근거: reviews/ADMIN_POLISH_BACKEND.md.

## 관리자 후속 개선 계약 (2026-12-18)

뉴스 HTML img는 data-media-id가 bodyImageIds에 속한 실제 이미지여야 한다. 서버는 src를 해당 미디어의 정식 URL로 교체하고 안전한 alt만 허용한다. bodyImageIds는 문서 첫 등장 순서이며 최대20개다. 테마 HTML은 이미지를 허용하지 않는다. 연구원 정렬 API는 기존 전체 items 계약을 유지하면서 역할 계층, 역할 내 CURRENT→ALUMNI 그룹 순서를 검증한다. 그룹 내부 순열만 허용하고 잘못된 그룹 순서는400, 오래된 버전은409다. DB 변경은 없다. 상세: reviews/ADMIN_EDITOR_FOLLOWUP_BACKEND.md.

## 2026-12-18 편집 개선 계약

뉴스 nullable bodyHtml, 테마 nullable descriptionHtml을 추가하며 정제된 HTML을 우선한다. 기존 Markdown도 지원한다. 본문을 비울 때 HTML null과 Markdown 빈 문자열을 함께 보낸다. PUT /api/v1/admin/members/order 및 /api/v1/admin/themes/order는 {items:[{id,version}]} 전체 목록을 원자적으로 저장하고 {items:[{id,version,sortOrder}]}를 반환한다. 누락·중복·버전 충돌은409 VERSION_CONFLICT. POST sortOrder 생략은 마지막 추가, PUT 생략은 기존 순서 유지다. 관리자 coverImageId는 명시적 선택이며 coverImage는 첫 본문 이미지 대체값을 포함할 수 있다. 상세 계약은 reviews/ADMIN_USABILITY_BACKEND.md 참고.

문서 상태: 사용자 개발 시작 승인 · API 구현·검증 진행 중 · 2026-12-17

기능·화면 범위는 [FEATURE_SPEC.md](FEATURE_SPEC.md)를 따른다. 아래 URL은 구현 예정이며 현재 배포된 API가 아니다.

구현 위치는 `C:\hnvWeb`, 저장소는 `kimtaehee829/lab_prac`이다. 사용자 승인에 따라 개발을 시작했다. [개발 결정](DEVELOPMENT_DECISIONS.md)의 언어·DTO·credentialVersion·상태 검증 규칙을 함께 적용한다. 이 문서의 운영 배포는 아직 완료되지 않았다.

## 1. 구조와 요청 경로

```text
방문자·관리자 브라우저
  → React / Vercel
  → 같은 사이트의 /api/v1/* 경로
  → Vercel 프록시 → Spring Boot
  → MySQL / 외부 이미지 저장소
```

- 공개 조회: `/api/v1/public/**`
- 인증: `/api/v1/auth/**`
- 관리자 CRUD: `/api/v1/admin/**`
- Spring 패키지: `auth`, `news`, `member`, `organization`, `theme`, `site`, `media`, `common`, `config`.
- `organization`은 HnV 구성원 정보를 역할별로 묶어 조회하는 기능이며 자체 팀 엔티티·테이블·CRUD는 없다. 모든 연구원은 HnV 소속이다.
- 각 기능은 Controller → Service → Repository 구조로 나누고 DTO를 사용한다. JPA 엔티티를 그대로 응답하지 않는다.
- 브라우저는 같은 출처의 상대 경로로 API를 호출한다. 외부 API 서버의 직접 호출을 기본으로 삼지 않는다.
- 프록시는 경로·메서드·본문·쿠키·`Set-Cookie`를 전달한다. 쿠키의 Domain은 지정하지 않는다.
- 관리 API의 인증·권한 검사는 Spring 서버가 수행하므로 원본 서버 주소를 알아도 우회할 수 없다.
- 실제 배포 전 프록시의 쿠키 전달·업로드 크기·인증 응답 비캐싱을 확인한다. 프리뷰 환경에서 운영 DB로 쓰지 않는다.

## 2. 공통 규칙

| 항목 | 계약 |
| --- | --- |
| 형식 | 기본 JSON, UTF-8; 업로드만 `multipart/form-data` |
| ID | 숫자 증가형 DB ID를 JSON·URL에서는 문자열로 표현 |
| 시간 | ISO 8601 UTC, 예: `2027-03-10T04:00:00Z`; 화면 표시는 Asia/Seoul |
| 발행 월 | `YYYY-MM`; 현재 서울 기준 월 이하, 유효한 월만 허용 |
| 페이지 | `page`는 0부터, `size` 기본 12·최대 50 |
| 검색 | `q` 최대 100자; 제목·요약 검색; 파라미터 바인딩 사용 |
| 목록 응답 | `items`, `page`, `size`, `totalElements`, `totalPages` |
| 단건 응답 | 객체 직접 반환; 공통 `success/data` 래퍼는 사용하지 않음 |
| 생성 | `201 Created` + `Location` + 생성 객체 |
| 조회·수정 | `200 OK` + 객체 |
| 삭제·로그아웃 | `204 No Content` |
| 정렬 | 공개 뉴스는 `publishedAt DESC, id DESC`; 기타 목록은 지정한 역할·표시 순서 후 ID |
| 캐시 | 1차 버전 모든 API `Cache-Control: no-store`; 공개 내용은 런타임 조회 |
| 동시 수정 | 콘텐츠 수정·상태 변경 본문에 현재 `version`; 삭제는 `?version=3`; 충돌 시 `409`. 인증·비밀번호 변경에는 이 규칙을 적용하지 않음 |

저장 이후 다른 브라우저는 다음 조회·새로고침에 변경을 확인한다. 실시간 푸시 반영은 제공하지 않는다.

### 상태·검증

- `400`: JSON 형식, 필수값, 날짜·필터·ID·연결 대상 검증 실패
- `401`: 미로그인·만료 세션으로 보호 API 호출
- `403`: 권한 부족, 유효하지 않은 CSRF 토큰 또는 필수 비밀번호 변경 미완료 (`PASSWORD_CHANGE_REQUIRED`)
- `404`: 존재하지 않거나 삭제된 리소스; 공개 API에서는 임시·숨김 콘텐츠도 동일하게 처리
- `409`: 버전 충돌, 사용 중 이미지 삭제
- `413`: 업로드 크기 초과
- `415`: 지원하지 않는 파일 형식
- `429`: 로그인 시도 제한
- `503 WRITE_RETRY_REQUIRED`·`IMAGE_PROCESSING_BUSY`: 잠시 후 같은 요청 재시도 (`Retry-After`); 버전 충돌과 구분
- `500/503`: 서버 또는 저장소 장애; 내부 예외·DB 접속 정보는 응답하지 않음

오류 형식은 Spring의 `ProblemDetail`을 바탕으로 `application/problem+json`을 사용한다.

```json
{
  "type": "about:blank",
  "title": "입력값을 확인해주세요.",
  "status": 400,
  "detail": "발행 월은 YYYY-MM 형식이어야 합니다.",
  "code": "VALIDATION_FAILED",
  "fieldErrors": [{"field": "issueMonth", "message": "올바른 월을 입력해주세요."}]
}
```

## 3. 인증·권한

관리자는 Spring Security의 서버 세션을 사용한다. 브라우저에 JWT를 저장하지 않는다.

| 메서드 | 경로 | 접근 | 역할 |
| --- | --- | --- | --- |
| GET | `/api/v1/auth/csrf` | 누구나 | 세션에 연결된 CSRF 토큰 조회 |
| POST | `/api/v1/auth/login` | 누구나 + CSRF | ID·비밀번호 로그인; 필수 변경 상태 반환 |
| GET | `/api/v1/auth/me` | 로그인 필요 | 계정 ID·로그인 ID·권한·비밀번호 변경 필요 여부 |
| PUT | `/api/v1/auth/password` | 로그인 필요 + CSRF; 초기 로그인 세션도 가능 | 현재 비밀번호 확인 후 비밀번호 변경, 모든 기존 세션 종료 |
| POST | `/api/v1/auth/logout` | 로그인 필요 + CSRF | 세션 무효화·쿠키 만료 |

### 로그인 흐름

1. `GET /auth/csrf`를 호출한다. 서버는 익명 세션을 필요 시 만들고 `{ "token": "…", "headerName": "X-CSRF-TOKEN" }`을 반환한다.
2. `POST /auth/login`에 `{ "loginId": "admin", "password": "0000" }`과 `X-CSRF-TOKEN`을 보낸다. `admin`은 설정 가능한 개발 기본 ID다.
3. 서버는 비밀번호 해시를 검증하고 활성 관리자만 로그인시킨다. 성공하면 세션 ID를 교체하고 인증 정보를 Spring Session에 저장한다.
4. 최초 로그인은 `200`으로 `{ "id": "1", "loginId": "admin", "role": "ADMIN", "requiresPasswordChange": true }`를 응답한다. DB ID와 로그인 ID는 별개다.
5. 로그인 뒤 `/auth/csrf`를 다시 호출해 새 토큰을 받는다. 인증·로그아웃 후 이전 토큰을 재사용하지 않는다.
6. `requiresPasswordChange=true`이면 `/admin/change-password`로 이동한다. 서버는 CSRF 조회·현재 인증 상태 확인·비밀번호 변경·로그아웃 외에 모든 관리자 데이터 조회·변경을 `403 PASSWORD_CHANGE_REQUIRED`로 거부한다. 공개 GET은 일반 방문자와 동일하게 이용할 수 있다.
7. `PUT /auth/password`에 `{ "currentPassword": "0000", "newPassword": "새 비밀번호" }`와 CSRF 헤더를 보낸다. 새 비밀번호 확인은 화면에서 검증하며 API에는 별도 확인 필드를 보내지 않는다.
8. 성공 시 비밀번호 해시·변경 시각·필수 변경 상태와 credentialVersion 증가를 한 트랜잭션으로 반영한다. 로그인 때 계정 credentialVersion을 세션에 저장하고 매 인증 요청에서 DB와 비교하므로 모든 이전 세션은 세션 행 삭제 성공 여부와 무관하게 거부된다. `204`와 현재 쿠키 만료를 응답한다.
9. 새 익명 세션과 CSRF 토큰을 받고 새 비밀번호로 다시 로그인한다. 정상 응답은 `requiresPasswordChange=false`다. 이후 관리 요청은 세션 쿠키·CSRF 헤더를 보낸다.
10. `401`이면 로그인 상태를 초기화하고 편집 내용을 보존한다. 일반 관리자도 동일 API로 자신의 비밀번호를 변경할 수 있다.

### 초기 계정·비밀번호 변경 규칙

- 초기 ID는 설정 가능한 `admin`을 개발 기본값으로 사용한다. `loginId`는 4~32자의 영문 소문자·숫자·밑줄·하이픈으로 구성하며 고유하다. 로그인은 이메일이 아닌 `loginId`로만 처리한다.
- 최초 계정 생성용 서버 운영 명령이 비밀번호 `0000`을 BCrypt로 해시하고 `requiresPasswordChange=true`, `passwordChangedAt=null`로 저장한다. 이미 생성된 계정은 초기화 명령이 덮어쓰지 않는다.
- 재시작·재배포·DB 스키마 마이그레이션은 계정의 비밀번호나 필수 변경 상태를 초기화하지 않는다. 초기 비밀번호가 변경된 뒤에는 `0000`이 더 이상 유효하지 않다.
- 운영 환경을 외부에 공개하기 전에 최초 비밀번호 변경을 완료한다. 실제 새 비밀번호와 계정 데이터는 Git에 올리지 않는다.
- 새 비밀번호는 8~64자, UTF-8 기준 72바이트 이하이며 `0000` 또는 현재 비밀번호와 같을 수 없다. 최초 설정 전용 4자리 예외를 일반 비밀번호 변경 정책에 적용하지 않는다.
- 현재 비밀번호가 틀린 변경 요청은 `400 CURRENT_PASSWORD_INVALID`, 정책 위반은 `400 PASSWORD_POLICY_VIOLATION`이다. 실패 시 해시·필수 변경 상태를 유지한다. 현재 비밀번호 검증 실패도 로그인 실패 제한에 포함한다.
- 미변경 상태를 프론트 가드만으로 판단하지 않는다. Spring 서버가 계정 상태와 세션 발급 시각을 검사하고 우회 요청도 차단한다.

- 운영 쿠키: `__Host-HNVSESSION`, `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, Domain 미지정.
- 로컬 HTTP 개발에서는 전용 프로필의 일반 이름 쿠키를 사용한다. 운영의 Secure 설정을 로컬 편의를 위해 낮추지 않는다.
- 세션 유휴 만료: 30분. 세션 저장소는 Spring Session JDBC/MySQL.
- 비밀번호는 BCrypt 해시로 저장한다. 비밀번호·세션 ID·CSRF 토큰은 로그에 기록하지 않는다.
- 로그인 실패는 동일한 `401` 메시지를 사용한다. 로그인 ID+실제 연결 IP 조합으로 15분 내 5회 실패하면 15분 제한, `429`와 `Retry-After`를 반환한다. IP 단독에는 더 높은 한도를 적용하며 상태는 DB로 공유한다. 클라이언트가 보낸 X-Forwarded-For 등은 기본적으로 신뢰하지 않는다.
- `/api/v1/admin/**`는 활성 `ADMIN`이며 `requiresPasswordChange=false`인 계정만 허용한다. 인증 API는 위 표의 접근 규칙을 적용하고, 공개된 GET 경로 외에는 기본 거부한다. CORS 허용 자체는 인증 수단이 아니다.
- 인증 오류는 API에서 HTML 로그인 페이지로 리다이렉트하지 않고 JSON으로 반환한다.
- 보호 경로의 미로그인 요청은 `401`이 우선하도록 오류 처리를 맞춘다. 로그인 요청과 인증된 관리자의 변경 요청에서 CSRF 실패는 `403`이다.

## 4. 공개 조회 API

모든 경로의 접두사는 `/api/v1/public`이며, 인증 없이 GET만 허용한다.

| 경로 | 파라미터 | 응답·용도 |
| --- | --- | --- |
| `/home` | 없음 | 소개·대표 이미지, 테마 최대 3개, 최근 발행 월, 해당 월 뉴스 최대 3개; 연구원 미리보기·연락처·주소 없음 |
| `/news` | `month`, `year`, `category`, `q`, `page`, `size` | 공개 뉴스 요약 목록; 월 필터 생략 시 전체 |
| `/news/archive` | 없음 | 공개 글이 있는 월과 글 개수, 월 내림차순 |
| `/news/{id}` | 없음 | 공개 뉴스 상세 |
| `/members` | `membershipStatus`, `role`, `page`, `size` | 공개 연구원 요약과 입력된 프로필 링크 |
| `/members/{id}` | 없음 | HnV 소속 공개 프로필·링크, 참여 테마, 관련 뉴스 최대 5개 |
| `/organization` | 없음 | `labName`과 역할별 현재 공개 구성원 `groups`; 팀·보고 관계 없음 |
| `/themes` | `page`, `size` | 공개 테마 목록 |
| `/themes/{id}` | 없음 | 테마 설명, 공개 참여 연구원, 관련 뉴스 최대 5개 |

- `month`와 `year`는 함께 지정하지 않는다. 조합 시 `400`이다.
- 메인과 뉴스 화면의 최초 월 선택은 `/home.latestNewsMonth` 또는 아카이브 첫 항목을 사용한다.
- 뉴스가 없으면 월은 `null`, 뉴스 목록은 빈 배열이며 빈 상태 안내를 표시한다.
- 공개 DTO에서 내부 메모, 관리자 ID, 저장소 키, 비공개 이메일, 숨김·삭제 연결 대상을 제외한다.
- 조직도는 도표와 목록 화면에서 같은 데이터를 사용한다. 추정한 보고 관계를 서버가 생성하지 않는다.
- `/home`에는 `members`, `featuredMemberIds`, `contactEmail`, `address` 필드를 반환하지 않는다. 메인 푸터도 연락처를 표시하지 않는다.
- `/organization`의 `groups`는 `{ role, label, members }` 배열이다. 역할 순서는 교수·박사후연구원·박사과정·석사과정·석박사통합·학부연구생이며 구성원은 `sortOrder`, ID 순이다. 졸업생은 `/members?membershipStatus=ALUMNI`로 조회한다.
- 연구원 목록·상세의 `links`에는 값이 있는 `websiteUrl`, `linkedinUrl`, `googleScholarUrl`만 포함한다. 공개 이메일은 별도의 `email` 필드로 공개 설정일 때만 반환한다. 클라이언트는 이 값으로 아이콘 링크를 만든다.

### 뉴스 목록 응답 예시

`GET /api/v1/public/news?month=2027-03&page=0&size=12`

```json
{
  "items": [
    {
      "id": "12",
      "title": "연구 프로젝트 소개 — 예시",
      "summary": "연습용으로 등록한 연구 소식입니다.",
      "issueMonth": "2027-03",
      "category": "RESEARCH",
      "coverImage": null,
      "publishedAt": "2027-03-10T04:00:00Z"
    }
  ],
  "page": 0,
  "size": 12,
  "totalElements": 1,
  "totalPages": 1
}
```

위 예시는 스키마 설명용이며 현재 등록된 실제 소식이 아니다.

## 5. 관리자 공통 CRUD

아래 경로는 모두 `/api/v1/admin` 접두사를 사용하고 비밀번호 변경을 완료한 `ADMIN` 권한을 요구한다. 변경 메서드는 CSRF도 요구한다.

| 메서드 | 경로 | 기능 |
| --- | --- | --- |
| GET | `/dashboard` | 삭제 제외 콘텐츠 수, 임시 뉴스 수, 최근 수정 최대 10건 |
| GET | `/news` | `status`, `month`, `category`, `q`, `page`, `size`; 기본값은 미삭제 공개·임시·숨김 글 전체 |
| GET | `/news/{id}` | 숨김·임시 상태를 포함한 편집 데이터; 삭제 글은 `404` |
| POST | `/news` | 임시 뉴스 생성 |
| PUT | `/news/{id}` | 뉴스 전체 편집 필드 저장; 상태는 변경하지 않음 |
| PATCH | `/news/{id}/status` | 임시·공개·비공개 전환 |
| DELETE | `/news/{id}?version={n}` | 논리 삭제 |
| GET | `/members` | `membershipStatus`, `role`, `isVisible`, `q`, `page`, `size`로 목록 조회 |
| GET | `/members/{id}` | 연구원 편집 데이터 |
| POST | `/members` | 연구원 생성 |
| PUT | `/members/{id}` | 프로필·공개 여부·순서 수정 |
| DELETE | `/members/{id}?version={n}` | 연구원 논리 삭제 |
| GET | `/themes` | `isVisible`, `q`, `page`, `size`로 목록 조회 |
| GET | `/themes/{id}` | 테마 편집 데이터 |
| POST | `/themes` | 테마 생성 |
| PUT | `/themes/{id}` | 테마·참여 인원·공개 여부·순서 수정 |
| DELETE | `/themes/{id}?version={n}` | 테마 논리 삭제 |

`PUT`은 문서에 정의한 편집 필드 전체를 보내는 방식이다. 선택 값 제거는 `null`, 연결 제거는 빈 배열을 보낸다. ID·작성자·발행 시각은 클라이언트가 바꿀 수 없다. `POST /news`의 초기 상태는 항상 `DRAFT`다.

- 관리 뉴스 목록·상세는 `status`를 반환한다. 프론트는 `HIDDEN`을 ‘숨김’ 배지로 표시하며 본문 조회·수정·재공개를 허용한다.
- `status` 필터 미지정 시 `DRAFT`, `PUBLISHED`, `HIDDEN`을 모두 조회한다. `deletedAt`이 있는 글은 어떤 필터에서도 반환하지 않고 직접 관리 상세 요청도 `404`다. 별도 삭제 글 조회·복원 API는 제공하지 않는다.
- `/teams` API와 팀 관련 필터는 만들지 않는다. 역할별 구성은 연구원 데이터에서 자동으로 계산한다.

### 뉴스 입력

| 필드 | 타입 | 규칙 |
| --- | --- | --- |
| `title` | string | 필수, 1~150자 |
| `summary` | string | 임시 저장 때 빈 값 허용, 최대 300자; 공개 시 필수 |
| `issueMonth` | string | 필수, `YYYY-MM`, 현재 서울 기준 월 이하 |
| `category` | enum | `RESEARCH / PUBLICATION / AWARD / PEOPLE / EVENT / NOTICE` |
| `bodyMarkdown` | string | 최대 50,000자; 공개 시 빈 본문 거부 |
| `coverImageId` | string 또는 null | 미삭제 이미지 ID |
| `bodyImageIds` | string[] | 최대 20개, 중복 불가; 본문 다음에 지정 순서로 갤러리 표시 |
| `memberIds` | string[] | 최대 100개, 미삭제 연구원 ID, 중복 불가 |
| `themeIds` | string[] | 최대 20개, 미삭제 테마 ID, 중복 불가 |
| `version` | number | 수정 시 필수; 생성 시 보내지 않음 |

본문에서 임의 이미지 URL을 렌더링하지 않는다. 이미지는 `coverImageId`·`bodyImageIds`로 연결해 참조와 삭제 여부를 추적한다. 일반 링크는 `https` 또는 `http`만 허용하고 원시 HTML은 무시한다.

```json
{
  "title": "연구 프로젝트 소개 — 예시",
  "summary": "연습용 뉴스입니다.",
  "issueMonth": "2026-12",
  "category": "RESEARCH",
  "bodyMarkdown": "## 연구 소개\n연습용 본문입니다.",
  "coverImageId": "31",
  "bodyImageIds": [],
  "memberIds": ["8"],
  "themeIds": ["2"],
  "version": 3
}
```

상태 전환: `PATCH /news/12/status`에 `{ "status": "PUBLISHED", "version": 4 }`를 보낸다. 필수값과 참조를 검증하고 최초 공개 시각을 기록한 뒤 버전 5의 객체를 반환한다. 같은 상태를 다시 요청해도 발행 시각을 바꾸지 않는다.

### 연구원·테마 입력

| 대상 | 편집 필드 |
| --- | --- |
| 연구원 | `nameKo`(필수·100자), `nameEn`(선택·100자), `role`, `membershipStatus`, `bio`(5,000자), `researchKeywords`(최대 10개·각 50자), `photoId`, `email`(선택), `showEmail`, `websiteUrl`, `linkedinUrl`, `googleScholarUrl`(각 선택·HTTPS·2,048자), `sortOrder`, `isVisible`, 수정 시 `version` |
| 테마 | `title`(필수·100자), `summary`(300자), `descriptionMarkdown`(20,000자), `imageId`, `memberIds`(최대 100개), `sortOrder`, `isVisible`, 수정 시 `version` |

- `role`: `PROFESSOR`, `POSTDOC`, `PHD`, `MS`, `INTEGRATED`, `UNDERGRADUATE`. `INTERN`, `STAFF`는 허용하지 않는다.
- `membershipStatus`: `CURRENT`, `ALUMNI`.
- `sortOrder`: 0~9999의 정수, 값이 작을수록 먼저 표시한다. 같으면 ID 오름차순이다.
- `isVisible`: boolean. 기본 false로 생성하며 관리자가 공개할 때 필수 소개·연결을 검증한다.
- 연구원의 연구실 소속은 HnV 고정이며 개인별 소속·팀 입력은 받지 않는다. 연구실의 대학·학부 소개는 `SiteSettings.affiliation`으로 관리한다.
- `linkedinUrl`은 호스트가 `linkedin.com` 또는 그 하위 도메인이어야 한다. `googleScholarUrl`은 `scholar.google.com` 또는 `scholar.google.co.kr`의 프로필 URL이어야 한다. 서버가 URL 파싱으로 검증한다.
- 링크 제거 시 `null`을 보낸다. 비어 있는 링크의 아이콘은 표시하지 않는다. 외부 프로필 링크를 서버가 직접 방문하거나 내용을 수집하지 않는다.
- 공개 화면은 홈페이지·LinkedIn·Google Scholar·공개 이메일 아이콘을 프로필에 표시한다. 아이콘별 `aria-label`·툴팁과 새 탭의 `noopener noreferrer`를 적용한다. 표현 참고: [POSTECH Members](https://cvlab.postech.ac.kr/page/members).
- 공개 테마의 제목·요약·상세 설명은 필수다. 숨김 인물은 공개 응답에서 제외한다.
- 관계·순서·수정 버전은 하나의 트랜잭션으로 반영한다. 오래된 버전이면 일부 연결도 저장하지 않는다.

## 6. 메인 설정 API

| 메서드 | 경로 | 기능 |
| --- | --- | --- |
| GET | `/api/v1/admin/site-settings` | 편집할 현재 설정 |
| PUT | `/api/v1/admin/site-settings` | 전체 설정 저장·즉시 반영 |

```json
{
  "labName": "HnV Lab",
  "affiliation": "삼육대학교 인공지능융합학부",
  "headline": "컴퓨터 비전과 딥러닝을 연구합니다.",
  "introduction": "연구실 소개 문구를 입력합니다.",
  "heroImageId": null,
  "heroImageAlt": "",
  "featuredThemeIds": [],
  "featuredNewsIds": [],
  "version": 1
}
```

- `labName` 100자, `affiliation` 200자, `headline` 150자, `introduction` 3,000자, `heroImageAlt` 300자.
- 연구실명·소속·headline·소개는 필수다. `contactEmail`, `address`, `featuredMemberIds`는 메인 설정 스키마에서 제거하며 해당 값이 입력되면 `400 UNKNOWN_FIELD`로 안내한다.
- 추천 테마 최대 3개, 뉴스 최대 3개. 배열 순서가 표시 순서이며 중복 ID는 거부한다.
- 추천 뉴스는 공개 상태여야 한다. 메인에서는 가장 최근 발행 월에 속한 추천 글만 우선 사용한다.
- 설정은 단일 행이다. 기본 행을 DB 마이그레이션으로 만들고 중복 생성 API는 제공하지 않는다.
- 저장 시 전체 검증과 관계 반영을 원자적으로 수행한다. 공개 참조가 바뀌면 저장을 거부한다.
- `heroImageAlt`가 있으면 이미지의 기본 대체 텍스트보다 우선한다. 없으면 이미지 메타데이터를 사용한다.

## 7. 이미지 API

| 메서드 | 경로 | 기능 |
| --- | --- | --- |
| POST | `/api/v1/admin/media` | multipart 이미지 업로드; `file`, `altText`, `sourceCredit` |
| GET | `/api/v1/admin/media` | `q`, `inUse`, `page`, `size`로 목록 조회 |
| GET | `/api/v1/admin/media/{id}` | 편집 메타데이터·사용 중 콘텐츠 목록 |
| PUT | `/api/v1/admin/media/{id}` | `altText`, `sourceCredit`, `version` 수정; 원본 파일 교체는 새 업로드 |
| DELETE | `/api/v1/admin/media/{id}?version={n}` | 미사용 이미지 삭제 요청 |

- 서버 요청 크기는 이미지 5 MiB와 multipart 오버헤드를 수용하도록 설정한다. 프록시 제한이 더 작으면 프론트·API·명세의 공통 상한을 실제 배포 전에 맞춘다.
- 전체 2,500만 화소를 넘으면 `413 IMAGE_PIXEL_LIMIT`으로 거부한다.
- MIME과 실제 이미지 형식을 함께 확인하고 디코딩 후 가로·세로 제한을 검사한다. SVG·실행 파일·손상 이미지는 거부한다.
- 업로드 응답에는 `id`, `url`, `contentType`, `sizeBytes`, `width`, `height`, `altText`, `sourceCredit`, `version`이 포함된다.
- `altText`는 최대 300자, `sourceCredit`은 최대 500자다. `inUse`는 임시·숨김 콘텐츠를 포함한 미삭제 콘텐츠의 참조 여부다.
- URL은 HTTPS이며 삭제 전까지 재배포와 무관하게 유지한다. 원래 파일명을 저장소 키로 사용하지 않는다.
- 삭제 시 모든 본문·대표 이미지·설정 참조를 검사한다. 사용 중이면 `409 MEDIA_IN_USE`와 관리자에게만 사용 위치를 반환한다.
- 이미지 참조 추가와 삭제는 동일 이미지 행의 트랜잭션 잠금으로 경쟁을 막는다.
- 미사용 이미지 삭제는 DB에서 먼저 삭제 표시하고 스토리지 삭제 작업을 기록한 뒤 `204`로 응답한다. 스토리지 실패는 재시도한다. 외부 CDN 캐시 때문에 기존 파일 URL이 즉시 사라지는 것은 보장하지 않는다.
- 업로드 후 DB 저장 실패로 생긴 고아 파일은 보상 삭제하고 실패 시 정리 대상으로 남긴다.

## 8. DB·관계·공개 처리

- 콘텐츠 관계는 외래 키와 연결 테이블로 관리한다. 공개 제외를 JPA 기본 직렬화에 의존하지 않고 조회 조건·DTO 조립에서 적용한다.
- `NewsPost.status`와 모든 콘텐츠의 `deletedAt`을 항상 함께 확인한다.
- 뉴스에 연결한 연구원·테마를 숨겨도 과거 뉴스 본문은 유지한다. 관련 항목의 제목·이름·링크는 공개 DTO에서 제외한다.
- `Team` 엔티티·테이블·연결 테이블·팀 책임자 제약은 없다. 역할별 구성은 현재 공개 HnV 연구원 조회의 결과다.
- 숨김 뉴스는 관리 조회에서 유지하고 삭제 뉴스는 공개·관리 조회 모두에서 제외한다. 내부 논리 삭제 행을 관리 API로 우회 조회하지 않는다.
- 뉴스 발행·대표 콘텐츠 지정·이미지 참조와 논리 삭제의 검증 및 변경은 트랜잭션으로 처리한다. 동시에 숨김·삭제가 발생해도 공개 조회에서 반드시 재필터링한다.
- 검색 조건 조합, 상태·월·발행 시각, 연결 테이블의 외래 키에 맞는 인덱스를 둔다.
- MySQL 접속 정보와 스토리지 비밀키는 백엔드 환경변수에서만 읽는다. `VITE_*` 변수와 공개 응답에는 포함하지 않는다.

## 9. 계약 검증 항목

| 확인 | 기대 결과 |
| --- | --- |
| 인증 없이 관리 목록 조회·변경 | `401`, DB 변경 없음 |
| 인증된 비관리자 요청 | `403` |
| 초기 ID·`0000` 로그인 | `200`, `requiresPasswordChange=true`, 비밀번호 변경 화면 이동 |
| 최초 비밀번호 변경 전 관리 API 직접 조회·변경 | `403 PASSWORD_CHANGE_REQUIRED`, DB 변경 없음 |
| 최초 비밀번호 변경 실패·현재 비밀번호 불일치 | 해시·필수 변경 상태 유지, 관리 기능 계속 차단 |
| 비밀번호 변경 성공 | `204`, 기존 세션 종료, 새 비밀번호 재로그인 필요 |
| 변경 후 `0000` 로그인·이전 세션 재사용 | `401` |
| 재시작·재배포 후 로그인 | 변경한 비밀번호 유지, 초기화 명령도 기존 계정을 덮어쓰지 않음 |
| 로그인 또는 인증된 관리자의 변경·업로드에 CSRF 누락 | `403`, 상태 변경 없음 |
| 임시·숨김·삭제 뉴스 ID 직접 공개 조회 | 모두 `404` |
| 숨김 뉴스 관리 목록·상세 조회 | `200`, `status=HIDDEN`, 화면에 ‘숨김’ 배지·수정·재공개 제공 |
| 삭제 뉴스 관리 목록·직접 상세 조회 | 목록 제외, 상세 `404` |
| 숨김·삭제 연구원·테마가 연결된 공개 뉴스 조회 | 글은 표시, 비공개 연결 대상 정보는 제외 |
| 비공개 이메일이 있는 프로필 조회 | 이메일 필드 미포함 |
| LinkedIn·Google Scholar 입력·제거 | 입력한 링크만 공개 DTO에 포함, 아이콘 표시도 일치 |
| 인턴·직원 역할을 보내 연구원 생성 | `400`, 저장 안 됨 |
| HnV 역할별 구성 조회 | HnV 한 소속, 현재 공개 구성원만 포함, 팀 데이터 없음 |
| 로그아웃한 쿠키 재사용 | `401` |
| 최초 발행·숨김·재공개 | 최초 `publishedAt` 유지 |
| 없는 ID·삭제된 ID 연결 | `400`, 전체 저장 취소 |
| 동일 버전 동시 수정 | 한 요청만 성공, 다른 요청 `409` |
| 이미지 사용 중 삭제·삭제와 연결의 경쟁 | 사용 중 삭제 거부, 깨진 참조 없음 |
| 메인 조회·설정 편집 | 연구원 미리보기·연락처·주소와 관련 설정 필드 없음 |
| 메인 설정 저장 후 공개 재조회 | 재배포 없이 변경 반영 |
| 프록시 경유 로그인·로그아웃 | 세션 쿠키 설정·전달·만료 정상 |
| Spring 재시작·다중 인스턴스 | 세션 공유 정상, 만료 세션은 거부 |

## 10. 기술 참고

- [Spring Security: CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html): SPA 인증·로그아웃 후 CSRF 토큰 갱신을 구현할 때 참고한다.
- [Spring Framework: Error Responses](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html): RFC 9457 ProblemDetail 오류 응답 구현 참고.
- [Vercel Container Runtime](https://vercel.com/docs/functions/runtimes/container): Spring의 Vercel 컨테이너 배포 대안. 이 설계의 외부 API 서버 가정과 구분한다.

이 문서는 스키마·인증 계약을 정의한다. Spring·Java·Node 버전과 저장소 사업자는 실제 개발 시작 시 지원 버전을 확인한 뒤 고정한다.
