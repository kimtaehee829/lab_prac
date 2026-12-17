# Administrator usability backend changes

Date: 2026-12-18 (KST). Scope: staging `implementation/backend/**` and this report. The existing `domain/{feature}/{controller,dto,entity,repository,service}` and `global/` organization remains, with administrator accounts in `domain/admin` and authentication in `domain/auth`.

## Rich text contract

News requests and administrator/public responses accept/return nullable `bodyHtml`; theme equivalents accept/return nullable `descriptionHtml`. Both detail responses unwrap the corresponding base response, so the new properties are at the existing top level. Existing Markdown fields remain available and are stored without conversion. HTML-only and Markdown-only clients can save and publish. Nonblank sanitized HTML takes precedence for publication validation; null/blank HTML selects Markdown. To clear rich content and its legacy fallback, send HTML null and Markdown `""`.

`RichText` sanitizes on every news/theme write using jsoup 1.22.1 `Cleaner` and an explicit `Safelist.none()` allowlist: `p, br, strong, b, em, i, s, strike, u, h2, h3, ul, ol, li, blockquote, a`. The only retained user attributes are safe anchor `href`/`title` and a reconstructed `style="text-align: left|center|right"`. Valid legacy `align` attributes normalize to this style. Other CSS declarations, events, scripts, SVG, frames and all inline `img` elements are stripped. Absolute links allow only HTTP, HTTPS and mailto; relative and protocol-relative links are removed. Anchor `rel` is enforced. Empty paragraphs and explicit line breaks survive saving.

Visible text is required when publishing news, editing already published news, or saving a visible theme; their existing summary requirement remains. Validation parses HTML and examines its text, rejecting whitespace, nonbreaking spaces, zero-width format characters, scripts and image-only content. CommonMark 0.24.0 renders legacy Markdown for this validation only; it does not rewrite stored Markdown. A supplied HTML document emptied by sanitization is stored as `<p></p>`, so it cannot silently fall back to a previously populated Markdown body during publication checks.

News HTML accepts at most 200,000 raw characters and 50,000 visible characters; theme HTML accepts 80,000 raw and 20,000 visible characters. Existing Markdown size limits remain 50,000 and 20,000. The visible check applies to drafts and hidden themes too.

New dependency APIs were checked using Context7's `/jhy/jsoup` and `/commonmark/commonmark-java` documentation through its configured HTTP MCP endpoint. Relevant upstream references: [jsoup Cleaner](https://jsoup.org/apidocs/org/jsoup/safety/Cleaner), [jsoup Safelist](https://jsoup.org/apidocs/org/jsoup/safety/Safelist), [CommonMark Java usage](https://github.com/commonmark/commonmark-java#usage).

## Catalogue ordering contract

`PUT /api/v1/admin/members/order` and `PUT /api/v1/admin/themes/order` accept:

```json
{"items":[{"id":"123","version":4},{"id":"456","version":2}]}
```

The list must contain every nondeleted item exactly once, including hidden members/themes and alumni. Each entry needs a canonical positive string ID and nonnegative numeric version. An empty list is valid for an empty catalogue. Structural request validation returns 400. Duplicated IDs, missing/unknown/deleted items, newly added items absent from the snapshot and stale versions return 409 `VERSION_CONFLICT`, with a message directing the administrator to reload the entire catalogue.

Each service executes the operation in one transaction. A permanent `content_order_lock` row is locked first; member/theme create, update and logical delete use the same per-catalogue lock. This also serializes concurrent creation into an empty catalogue. Live content rows are subsequently locked in ascending ID order. Every requested ID and version is checked before any assignment; accepted items receive positions `0..N-1`, updated timestamps and new versions. The response returns those persisted versions in requested order:

```json
{"items":[{"id":"123","version":5,"sortOrder":0},{"id":"456","version":3,"sortOrder":1}]}
```

POST without `sortOrder` appends after the maximum live position, starting at zero for an empty catalogue. PUT without `sortOrder` preserves the existing position. Explicit compatible numeric requests remain accepted. Member/theme lists use `sortOrder` followed by ID; organization pages continue grouping members by role. Existing password-change enforcement, session authentication and CSRF filtering cover both new endpoints.

## Images and media

`News.getEffectiveCoverImage()` returns a live explicit cover, otherwise the first live body image in selected order. Public news cards/details, home cards and related news mappings all use this shared getter. Administrator `coverImage` also supplies the effective preview, while `coverImageId` continues to identify only the explicit choice. The getter does not modify the explicit cover or the selected image collection; fallback creates no duplicate references.

Existing media usage protection still blocks deleting images referenced by a news body, including hidden content. Upload API fields `altText` and `sourceCredit` already were optional and remain so; omitted alt text stores an empty string. No automatic metadata is required and no filesystem paths were added to responses.

## Migration and verification

`V3__administrator_usability.sql` adds nullable `news.body_html` and `research_theme.description_html` columns plus the two-row catalogue lock table. It contains no content rewrite or reset. V1/V2 were not edited. A read-only comparison with `C:/hnvWeb/backend/src/main/resources/db/migration` confirmed matching SQL content after normalizing the pre-existing line ending differences; byte hashes differ, so these files must not be recopied as part of this change.

Validation uses the existing `test` profile with in-memory H2 in MySQL compatibility mode; all bootstrap/reset SQL remains confined to those test databases. The application was not started against MySQL, and the real MySQL test suite was not run. No real `hnv` data, credentials, sessions or running processes were altered. No root synchronization, Git operation, commit or deployment was performed.

The first default test launch could not discover classes because of the Korean staging path encoding; a command-local Gradle daemon encoding setting corrected it. The default wrapper cache also needed the existing actual-user Gradle cache; the attempted fresh distribution download timed out. The successful verification command uses the installed Java 21 and existing Gradle 9.4.1 cache:

```powershell
$env:JAVA_HOME='C:/Program Files/Java/jdk-21.0.12'
.\gradlew.bat --gradle-user-home C:/Users/kimha/.gradle '-Dorg.gradle.jvmargs=-Dfile.encoding=COMPAT' test bootJar --no-daemon
```

Final result: **43 tests passed, zero failures/errors/skips; `bootJar` succeeded** (`BUILD SUCCESSFUL in 1m 18s`). This comprises 34 HTTP integration tests, one bootstrap test, two image processor tests, one S3 storage test using mocks, one month validation test, three rich text tests and one cover fallback test. The JAR is `implementation/backend/build/libs/hnv-0.0.1-SNAPSHOT.jar`. Focused coverage includes HTML/Markdown compatibility and precedence; sanitizer formatting, alignment and link attacks; empty publication and raw/visible limits; atomic duplicate/missing/stale/new-item rejection; returned persisted order versions; concurrent reorder winners; concurrent append positions; default append/preserve behavior and deleted-item exclusion; password/CSRF protection; thumbnail fallback/selection order/explicit override/home mapping; deleted image skipping and unchanged source references; uploads without optional metadata and media deletion protection.

Remaining integration: frontend integration/review in the coordinator's ownership and, only when separately authorized, applying V3 when starting the updated backend against the real database. This worker performed neither action.
