# Participant limits and managed image width

Date: 2026-12-18 (KST). Scope: `implementation/backend/**` and this report only. No migration edits or new dependencies were needed. No writes to `C:/hnvWeb`, real database operations, credential or service changes, `.env` access, Git actions, synchronization or deployment were performed.

## Participants

Removed `@Size(max = 100)` from `NewsRequest.memberIds` and `ThemeRequest.memberIds`. Both create and update now accept arbitrarily many participating member IDs, subject to the existing HTTP/request resource limits. The `ContentFinder.references` helper and domain reference mappings were inspected and have no additional participant count cap, so no helper change was necessary.

Existing validation still requires valid live managed IDs and rejects duplicate, nonexistent and deleted references. Referenced entities are locked in deterministic ID order, request order is retained, and failed updates roll back atomically. Authentication, CSRF, forced password changes and version checks remain unchanged. Media/body-image selection remains limited to 20 IDs, news theme links remain limited to 20 IDs, and unrelated text, query and pagination limits remain unchanged.

## Inline news image width

The managed-image sanitizer accepts an optional HTML `width` attribute on validated news `<img>` nodes. Its value must be canonical decimal digits representing an integer from **80 through 1600**, inclusive. Fractions, CSS units, percentages, signs, whitespace, leading zeros, empty attributes, expressions and out-of-range values return **400 `VALIDATION_FAILED`**, with the explanation `Inline image width must be an integer from 80 to 1600 pixels.` The bounded digit check runs before numeric conversion, so oversized numeric input is rejected safely.

An omitted width is kept absent; omitting it on a subsequent save resets the image to the frontend's default size. Legacy HTML without width remains compatible. Valid widths are stored in the existing HTML column and returned unchanged in administrator/public responses. No migration or media metadata update is involved.

Each image still must identify a live media item present in authoritative `bodyImageIds`. Client URLs are replaced with canonical managed URLs. The only retained image attributes are `data-media-id`, canonical `src`, bounded plain `alt` and optional validated `width`. Client `height`, styles, event handlers, `srcset` and other attributes are removed. Backend storage preserves no independent height constraint; the frontend owns `max-width:100%;height:auto` rendering so the intrinsic ratio and narrow-screen clamp are maintained. Text tags and theme image sanitization are unchanged.

Resizing does not change image identity, selected-image order, fallback cover selection, relationship count or media deletion protection. Image-only content still cannot satisfy publication text requirements.

## Verification

Added three HTTP tests and two sanitizer tests:

- Create and update both news and themes with **101 participating members**, preserve all IDs in reversed request order on update, and return all 101 visible members in public details.
- Reject duplicate, nonexistent and deleted participant IDs with 400 and preserve the previously saved content/version/references.
- Round-trip widths **80 and 1600** through published news and public detail responses, retain canonical image identity/URL and fallback cover, and keep referenced media protected from deletion.
- Reject malformed/out-of-range width inputs with 400 and leave saved HTML/version unchanged; reset by omitting width; strip client height and CSS.
- Check additional sanitizer values, including a normal interior width, huge numbers, fractions, units, percentages, signs, whitespace and expressions, while preserving theme/text-only sanitization.

Final result: **53 tests passed, zero failures/errors/skips; `bootJar` succeeded** on the first run (`BUILD SUCCESSFUL in 1m 29s`). Results comprise 40 HTTP integration tests, seven rich-text sanitizer tests and six existing bootstrap/image/storage/month/cover tests. The generated artifact is `implementation/backend/build/libs/hnv-0.0.1-SNAPSHOT.jar`.

Verification uses the existing in-memory H2 `test` profile in MySQL compatibility mode, Java 21 and cached Gradle 9.4.1:

```powershell
$env:JAVA_HOME='C:/Program Files/Java/jdk-21.0.12'
.\gradlew.bat --gradle-user-home C:/Users/kimha/.gradle '-Dorg.gradle.jvmargs=-Dfile.encoding=COMPAT' test bootJar --no-daemon
```

The real MySQL test suite was not run. Remaining work is frontend integration and coordinator review; this worker did not alter or restart the live site.
