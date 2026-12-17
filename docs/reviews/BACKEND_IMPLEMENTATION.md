# Backend implementation and verification

Completed locally on 2026-12-18 KST by the assigned Codex backend worker. Changes are restricted to `implementation/backend/` and this report. No credentials or actual `.env` files were read, no MySQL login was attempted, no remote resources were created, and no branch, commit, push, frontend, assets or `C:\hnvWeb` files were changed.

## Delivered

The worker delivered `implementation/backend/`, a standalone Java 21 / Spring Boot 4.2.0 project with Gradle wrapper JAR/scripts/settings, build configuration, source, Flyway migration, H2 test profile, Dockerfile, `.env.example`, and run documentation. The coordinator integrated it into the final repository's [backend/](../../backend/README.md). It uses package `kr.ac.syu.hnv` with one `HnVApplication` entry point. The generated official Initializr dependencies were the baseline; Jackson 3 APIs and Boot 4 test imports were compiled and executed successfully.

The scaffold originally pointed to Gradle 9.9.4. Its download failed with sandbox socket denial, then escalated connection timeouts from both the redirect and direct official hosts. The coordinator approved cached, Boot-compatible Gradle 9.4.1; the included wrapper is pinned to that version and was used successfully for final verification. Java used was `C:\Program Files\Java\jdk-21.0.12`.

Implemented API scope:

- Public home, news pagination/filter/search/archive/detail, members/detail, themes/detail and organization groups.
- Admin dashboard, news CRUD/status transitions, member CRUD, theme CRUD, site settings, media upload/list/detail/edit/delete.
- JSON login, current account, CSRF retrieval, password change and logout with server-side Spring Security context saved explicitly to Spring Session JDBC.
- JPA entities and MySQL-compatible Flyway schema for accounts, news, members, themes, settings, media, relational junctions/ordering, login limiter, persistent sessions and storage jobs.

Responses follow the frontend contract: direct JSON objects, string IDs, `items/page/size/totalElements/totalPages`, archive arrays, full related-card fields, flat editor IDs, returned versions and status/visibility fields. Admin member URLs appear at the top level and under `links`; public responses use `links` and omit email unless explicitly public. Deleted entities are absent even from admin detail; hidden content remains editable. Public linked objects are re-filtered. Main has no member preview, contact or address fields. Organization uses only the six permitted roles and current visible members; there is no Team/INTERN/STAFF model.

All JSON writes reject unknown properties. Validation covers content lengths, HTTPS/profile hosts, published-post summary/body on both publish and PUT, visible member English names, theme publication fields, IDs, references, duplicates, issue month using the Seoul clock, paging and filters. Owner timestamps always change for relationship-only edits; request versions are compared explicitly and JPA `@Version` also protects commits. Referenced rows are checked transactionally; images are locked for both reference creation and deletion. Published timestamps use microsecond precision to remain stable across MySQL/H2 persistence.

## Authentication and storage behavior

Bootstrap is an explicit operation, never normal-startup or migration behavior. It creates `admin` with BCrypt of the requested initial `0000`, requires a password change, leaves an existing account unchanged, and exits through the documented non-web command. Tests start the actual non-web application both with and without the flag. Keep external access blocked until initial password change and re-login are complete.

Login rotates the session ID and CSRF token and saves `SecurityContext` explicitly. Every authenticated request rechecks account activity and `credentialVersion`; mandatory password change blocks all admin reads/writes. Password changes atomically update BCrypt hash/change time/required state/version, invalidate the current session/cookie, and immediately make all old sessions unusable through version comparison. Old JDBC rows can remain until first use or normal expiration; authorization does not depend on row deletion. Production cookie is `__Host-HNVSESSION`, Secure, HttpOnly, SameSite=Lax, Path=/ with no Domain; local HTTP has its own cookie name. CSRF is required for unsafe requests, including login. Protected unauthenticated requests return JSON 401 even when CSRF is missing; authenticated CSRF failures return JSON 403. APIs are no-store and do not redirect to HTML login pages or generate a default admin password.

DB-backed login ID plus remote-address failure threshold is 5 per 15 minutes, with a higher IP-only threshold of 30. Lockouts last 15 minutes from reaching the threshold. Incorrect current-password attempts count too. A database mutex serializes attempts across instances. Default configuration ignores client forwarding headers; deployment-specific trusted proxy handling remains an operator decision. Password policy is 8–64 Unicode code points and at most 72 UTF-8 bytes, excluding the initial and current password.

Production uses an S3-compatible AWS SDK adapter with configurable HTTPS endpoint/public URL, bucket, region and access/secret keys; missing external-storage configuration fails closed. S3 request/connection timeouts are bounded. The application does not create buckets or set public ACLs. Local/test disk storage and readable `/media/**` routes are confined to those profiles.

Uploads check MIME plus actual format, file size up to 5 MiB, image headers and decoded dimensions up to 8000 per side. They apply EXIF orientation, re-encode without original metadata and use random keys. Sejda `webp-imageio:0.1.6` provides native WebP; an actual encode/decode/re-encode test passed on this Windows host. Metadata Extractor 2.19.0 reads orientation. The deployment platform must support the native WebP library.

Media use checks include draft/hidden news cover/body images, hidden members/themes and site hero images. Deletion soft-deletes metadata and inserts a durable storage job atomically. Jobs retry every ten seconds with exponential retry delays capped at 24 hours. Uploads first record a separately committed cleanup job due in one hour, then cancel it atomically with successful metadata persistence; interrupted/failed operations leave a cleanup target. The tests verify persisted retry state after an injected adapter outage and successful subsequent disk cleanup. CDN cache expiration remains external.

## Executed verification

Final command, run from `implementation/backend`:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-21.0.12'
$env:GRADLE_USER_HOME='C:\Users\kimha\.gradle'
.\gradlew.bat '-Dorg.gradle.jvmargs=-Dfile.encoding=COMPAT' test bootJar --no-daemon --console=plain
```

Result: **BUILD SUCCESSFUL in 44s**, exit 0. All **19 tests passed**, zero failures/errors/skips:

| Suite | Tests | Evidence covered |
| --- | ---: | --- |
| `BackendHttpTests` | 15 | Real random-port HTTP/Tomcat, Flyway/H2 MySQL mode, persisted JDBC sessions, CSRF/401 precedence, initial-password guard, session ID/token rotation, password policy and all-old-session invalidation/re-login, logout, generic failures and DB rate limits, persistence CRUD, public/admin hidden/deleted isolation, links/private email, invalid roles/unknown fields, published PUT validation, archive/latest month/site/dashboard, transactional relationships/reordering, stale and simultaneous version conflict, upload/static reads/MIME validation, hidden/draft/site image use, deletion outbox, injected storage failure/retry/orphan cleanup, actual WebP codec round trip, organization/alumni filtering |
| `BoundaryTests` | 3 | Production storage fails closed/HTTPS, Seoul month boundary, predecode image dimensions and size |
| `BootstrapTests` | 1 | Actual normal non-web startup creates no account; explicit non-web bootstrap creates once and is idempotent |

The first Windows test run could not load classes because the Korean source path was misdecoded in Gradle's JVM argument file. The command-local `file.encoding=COMPAT` option resolves it; Java source encoding is explicitly UTF-8. No global encoding setting or source relocation was required. Test-discovered repository proxy access, timestamp precision and non-web security configuration issues were fixed before the passing run.

Executable artifact: `implementation/backend/build/libs/hnv-0.0.1-SNAPSHOT.jar` (approximately 76 MB). Test XML/HTML evidence is under `implementation/backend/build/test-results/test/` and `build/reports/tests/test/`; build/cache files are ignored by Git. These tests exercise H2, not real MySQL.

## Local bootstrap, integration and remaining limits

From the backend directory, after the owner supplies private `../.env` MySQL settings:

```powershell
.\gradlew.bat bootRun --args='--spring.profiles.active=local --spring.main.web-application-type=none --hnv.bootstrap-admin=true'
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

`application-local.yml` imports `../.env` optionally as properties. Use an existing owner-provided MySQL account and an empty `utf8mb4` schema; Flyway initializes the tables and an English, explicitly labelled example site introduction. No member/news/theme practice data or account is inserted on normal startup. Docker build/run commands and production bootstrap/cookie/storage deployment notes are in the backend README.

The backend template includes `DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD, STORAGE_ENDPOINT, STORAGE_BUCKET, STORAGE_REGION, STORAGE_ACCESS_KEY, STORAGE_SECRET_KEY, STORAGE_PUBLIC_URL`. The coordinator must copy that schema to root `.env.example`; writing the root template was outside this worker's edit scope. The coordinator should copy source/wrapper/docs while excluding `build`, `.gradle`, `.gradle-home`, `var` and all actual secrets.

Still unverified externally: real MySQL migration/CRUD/session sharing, an actual S3-compatible provider/bucket/CDN, Docker runtime/native codecs in the image, Vercel proxy cookie/header forwarding and near-limit uploads, and browser frontend integration. No external deployment or GitHub upload was performed by this worker.

Known implementation limits: password recovery/reset CLI is not included (documented explicitly); admin content lists and dashboard use persisted JPA candidate rows with service-side filtering/pagination/aggregation, suitable for the practice site's small catalogue but requiring database-side pagination before scale; session revocation uses immediate credential-version rejection rather than eager deletion of every JDBC row. No required storage deletion/retry/outbox behavior is left as a placeholder.

References checked: [Spring Boot Jackson defaults](https://docs.spring.io/spring-boot/reference/features/json.html), [Boot 4 MVC test packages](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/webmvc/test/autoconfigure/package-summary.html), [Spring Boot system requirements](https://docs.spring.io/spring-boot/system-requirements.html), [WebP codec artifact](https://central.sonatype.com/artifact/org.sejda.imageio/webp-imageio/0.1.6), and [Gradle Windows argument-file encoding issue](https://github.com/gradle/gradle/issues/30304). Dependency availability was also verified by successful Gradle resolution and compilation.
