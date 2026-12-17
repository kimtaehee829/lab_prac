# Administrator editor follow-up: backend

Date: 2026-12-18 (KST). Changes are confined to `implementation/backend/**` and this report. No migration was needed; V1, V2 and V3 remain untouched. No writes to `C:/hnvWeb`, Git commands, real MySQL operations, credential changes, `.env` access or changes to existing live services were performed.

## Managed inline news images

The news sanitizer now uses a dedicated overload accepting a mapping of permitted media IDs to canonical URLs. `NewsReferences.managedImageUrls()` builds that mapping only from the live managed media already fetched and locked by the existing relationship validation. Theme sanitization and the generic text sanitizer retain their original text-only allowlist and remove inline images.

Each news HTML `<img>` must contain a canonical positive `data-media-id` that occurs in the request's authoritative `bodyImageIds`. Missing, noncanonical, unselected and unknown IDs return 400 `VALIDATION_FAILED`. Missing/deleted selected media are rejected by the existing locked relationship validation before the entity update. The existing maximum of 20 unique selected body image IDs remains enforced. Multiple HTML occurrences can refer to the same selected ID without duplicating the managed relationship.

Every client `src` is discarded and replaced with the managed media's stored URL. This rewrite also applies to malicious `javascript:`, `data:` and foreign tracking URLs supplied alongside a valid selected ID. An arbitrary image without a valid selected ID cannot survive. Output image attributes are limited to `data-media-id`, canonical `src` and plain, escaped `alt`; omitted alt becomes an empty string, and alt longer than 300 characters returns 400. All supplied image events, styles, `srcset`, dimensions and other attributes are removed. The image allowlist is constructed privately only after validating every image against the mapping; it is not enabled by the generic sanitizer.

Validated images stay in their original positions among paragraphs and inline text. The stored HTML is returned unchanged through the existing administrator/public news DTOs. The backend still returns `bodyImages` for legacy attachments and managed metadata; the frontend owns preventing an inline image from being displayed again as a trailing attachment. Image alt text does not satisfy the publication text requirement. Existing HTML limits remain 200,000 raw and 50,000 visible characters for news, with 80,000/20,000 for themes.

The first selected body image continues to provide the fallback cover without changing explicit `coverImageId` or adding duplicate relationship rows. Media deletion remains blocked while a body image relationship, explicit cover or other content use exists. Removing the inline image and its last authoritative relationship frees it for deletion; removing only its ID while leaving its HTML image is rejected. Markdown-only clients and legacy body-image attachments still work, and no stored content was rewritten.

## Member ordering groups

`PUT /api/v1/admin/members/order` retains the full-catalogue `{items:[{id,version}]}` request and existing response. All nondeleted members, including hidden and alumni, must appear exactly once. The existing catalogue mutex, deterministic row locks, complete ID/version validation and single transaction remain in place.

After that snapshot validation and before assigning positions, the domain service checks the requested group sequence. Roles must remain `PROFESSOR`, `POSTDOC`, `PHD`, `MS`, `INTEGRATED`, `UNDERGRADUATE`; within each role, CURRENT precedes ALUMNI. Empty groups can be omitted. IDs may be permuted inside one role/membership group. Interleaving or moving groups returns 400 `VALIDATION_FAILED`, with a clear message listing the permitted sequence, and makes no partial changes.

Accepted requests still return exactly the requested item order with unique global `sortOrder` values `0..N-1` and newly persisted versions. The validator uses the requested sequence and current locked member metadata, so legacy interleaved stored positions do not prevent the first canonical save. A role or membership edit since the snapshot increments the member's version and returns 409 `VERSION_CONFLICT` before the group check. Theme ordering is unchanged. Newly created members without an explicit position still append globally; existing public role grouping places them after earlier members in their group.

Saved-image library removal, caret insertion UI and contributor avatar links to a focused People entry are frontend work. Existing member identity and photo fields already support those links; this change does not remove compatible media endpoints.

## Verification

Added two sanitizer tests and three HTTP integration tests covering canonical URL injection resistance, allowed attributes and bounded alt, missing/noncanonical/unselected/deleted media, unchanged text/image positions in public responses, image-only publication rejection, usage protection and release, theme image removal, legacy order normalization, all 12 role/membership groups, within-group permutation, cross-group/interleaving rejection, atomic unchanged versions and stale role/membership conflicts. The earlier catalogue test now uses two alumni in the same group to preserve its valid within-group reorder scenario.

Final result: **48 tests passed, zero failures/errors/skips; `bootJar` succeeded** (`BUILD SUCCESSFUL in 1m 20s`). The XML results contain 37 HTTP tests, five rich-text sanitizer tests and six existing bootstrap/image/storage/month/cover tests. The generated artifact is `implementation/backend/build/libs/hnv-0.0.1-SNAPSHOT.jar` (77,146,171 bytes). The initial run exposed a test assertion using `message` instead of the API's established RFC Problem Details `detail` property; that assertion was corrected without changing the error response contract. The final run executed the updated tests and reused the already successful production JAR build because no production source changed between runs.

Verification command, run from `implementation/backend` using the existing Java 21 and Gradle 9.4.1 cache:

```powershell
$env:JAVA_HOME='C:/Program Files/Java/jdk-21.0.12'
.\gradlew.bat --gradle-user-home C:/Users/kimha/.gradle '-Dorg.gradle.jvmargs=-Dfile.encoding=COMPAT' test bootJar --no-daemon
```

The `test` profile uses in-memory H2 in MySQL mode; the real MySQL suite was not run. No new dependencies were chosen. Remaining work is frontend integration and coordinator review; this worker did not synchronize or restart the live site.
