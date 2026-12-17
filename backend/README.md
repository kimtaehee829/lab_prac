# HnV backend

Java 21, Spring Boot 4.2.0, Gradle 9.4.1, MySQL, Flyway, Spring Security and Spring Session JDBC. The Gradle wrapper is included. Gradle 9.4.1 is compatible with Boot 4.2 and replaces the scaffold's 9.9.4 after distribution downloads timed out on this machine.

## Code layout

Code is grouped by feature under `domain/{feature}/{controller,dto,entity,repository,service}`; shared code is in `global/{common,config,exception,security}`. Controllers only translate HTTP, services own transactions, and entities own their state rules. Public and admin responses are separate DTOs: anything added to an `Admin*Response` stays private. Row locks go through `EntityLocker`/`ContentFinder`; lock the edited row first, then linked rows, as the service comments describe. Lombok generates getters and constructors, so IDEs need annotation processing enabled.

## Local MySQL

Use an existing MySQL 8 installation and a database/account supplied by its owner. No database credentials are guessed or reset by this application. Create an empty `hnv` database with `utf8mb4` encoding and grant its application account schema migration and CRUD permissions. Flyway creates the tables and an explicitly labelled English example site introduction. It creates no account and no news, members or research themes.

Copy the variable names in [.env.example](.env.example) to a private `../.env`, then fill in your own DB connection values. `application-local.yml` imports that file optionally as Spring properties; unquoted `KEY=value` lines are expected. OS environment variables take precedence. Do not commit `.env` or include it in Docker images. Run commands from the backend directory:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-21.0.12'
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```

Local mode binds to `127.0.0.1:8080`, uses the ordinary `HNVSESSION` cookie and stores images under `var/media`. `GET /media/{random-key}` reads local images. This disk/HTTP mode is only for development. Normal/default startup requires all S3-compatible storage settings and HTTPS endpoint/public URLs; it fails closed if settings are missing. Production MySQL/storage values come from environment variables. Proxy forwarding headers are not trusted by default.

## Explicit first administrator

Keep the backend inaccessible from the public Internet during first setup. Run this command once against the configured database:

```powershell
.\gradlew.bat bootRun --args='--spring.profiles.active=local --spring.main.web-application-type=none --hnv.bootstrap-admin=true'
```

The command hashes the requested initial password `0000` with BCrypt for `admin`, sets `requiresPasswordChange=true`, then exits. If `admin` already exists it leaves all credentials and state unchanged. Normal startup and Flyway never bootstrap or reset accounts. Start the backend locally, log in, change the initial password, log in with the new password, and verify `GET /api/v1/auth/me` reports `requiresPasswordChange=false` before enabling external access. Production bootstrap uses the same flag with production environment configuration and no `local` profile.

The HTTP flow is `GET /api/v1/auth/csrf`, `POST /api/v1/auth/login` with JSON `{loginId,password}` and its `X-CSRF-TOKEN` header, another CSRF fetch after login, then `PUT /api/v1/auth/password` with `{currentPassword,newPassword}`. Password changes return 204, expire the current cookie, and increment `credentialVersion`; all previous sessions are rejected at their next request, even if their JDBC row remains until expiry. Obtain fresh CSRF and log in again. Every unsafe request requires a session CSRF token. Admin reads and writes are blocked while a password change is required.

Passwords must be 8–64 Unicode code points, at most 72 UTF-8 bytes, and differ from both the current password and `0000`. Login failures use the same response for missing, inactive and incorrect accounts. DB-backed limits are 5 failures per login ID plus remote address and 30 per remote address per 15 minutes; the threshold blocks for a further 15 minutes. Forwarded client IP headers are ignored. A database mutex serializes attempts across instances. Wrong current passwords count toward these limits. Login IDs must match exactly, while failures are counted case-insensitively. Expired counters are removed every five minutes and the table holds at most 10,000 rows: when full, the oldest counters with the fewest failures are evicted, active blocks are never evicted, and new logins get 429 only if every row is an active block.

Password recovery/reset is not implemented in the public API or an operational CLI. Existing administrators are never overwritten by bootstrap; arrange an audited recovery procedure before production use.

## Build and verify

```powershell
.\gradlew.bat test bootJar --no-daemon --console=plain
```

On Windows where a project path contains Korean characters and native argument-file decoding differs from Java's UTF-8 default, run:

```powershell
.\gradlew.bat '-Dorg.gradle.jvmargs=-Dfile.encoding=COMPAT' test bootJar --no-daemon --console=plain
```

This changes encoding only for that Gradle invocation. Java source compilation is explicitly UTF-8. Tests use H2 in MySQL mode, start real HTTP/Tomcat, and persist Spring Sessions in JDBC. H2 test results are not evidence of a successful connection or migration against real MySQL. Do not activate `test` against production. The executable JAR is `build/libs/hnv-0.0.1-SNAPSHOT.jar`.

```sh
docker build -t hnv-backend .
docker run --rm --env-file /private/path/hnv.env -p 8080:8080 hnv-backend
```

The Dockerfile builds a Java 21 bootJar and runs as an unprivileged user. The default production cookie is `__Host-HNVSESSION; HttpOnly; Secure; SameSite=Lax; Path=/` without Domain. Put the backend behind HTTPS and forward cookies/Set-Cookie and CSRF headers through the same-origin frontend proxy. Confirm upload-size forwarding with files near the 5 MiB limit before deployment.

## Media durability and operations

Uploads accept matching JPEG/PNG/WebP MIME and decoded format, at most 5 MiB, at most 8000 pixels per side and at most 25,000,000 pixels in total. One image is processed at a time per instance; a concurrent upload gets a retryable `503 IMAGE_PROCESSING_BUSY`. Processing a 25-megapixel image succeeded with a 512 MB heap and failed with 384 MB, so give the container at least 1 GB (the Dockerfile sets `MaxRAMPercentage=60`). Image headers are checked before raster decoding. EXIF orientation is applied, then the raster is re-encoded without original metadata. Metadata Extractor 2.19.0 handles orientation; Sejda `webp-imageio:0.1.6` supplies native WebP reading/writing. Startup requires registered WebP reader/writer and the test suite exercises an actual encode/decode/re-encode round trip. A deployment image/platform must support that dependency's native library.

Random storage keys replace user filenames. Production uses the AWS SDK 2.39.4 S3-compatible client with custom endpoint, path-style access, configured bucket/region/access/secret and stable HTTPS public base URL. Bucket public-read/CDN policy is configured by the operator; the application does not create remote resources or set public ACLs.

Media deletion locks the same row used by reference creation, checks references in hidden/draft/live site/news/member/theme content including body images, soft-deletes metadata and inserts a durable storage deletion job in one transaction. A worker claims up to ten due jobs one at a time every ten seconds, calls storage outside any database transaction, records completion in a separate short transaction (an interrupted claim is retried after five minutes), retries failures with exponential delays capped at 24 hours, and removes completed jobs. HTTP 204 acknowledges durable deletion intent; CDN cache expiry is external. Monitor `storage_task` for stuck/repeated failures.

Before uploading bytes, a separate transaction records a cleanup job due in one hour. The successful media metadata transaction cancels it. Failed uploads/DB commits and interrupted processes therefore leave a durable orphan cleanup task. The upload transaction refuses to publish metadata if its cleanup task is gone or has started. No original image is retained. Storage requests should complete within the one-hour cleanup window; configure deployment network timeouts appropriately.

API DTOs match `frontend/src/lib/types.ts`: string IDs, direct objects, `{items,page,size,totalElements,totalPages}` lists, array archive, and flat editor IDs/version/status. Unknown JSON fields are rejected. Deleted entities are absent even from admin detail; hidden entities remain editable. Public linked objects are filtered again and contain full card fields; email is only included when `showEmail` is enabled. Scalar and relationship-only edits advance owner versions; stale version writes return 409.

The initial implementation prioritizes correctness for this practice site: content filtering/pagination and dashboard aggregation currently load candidate rows with JPA and assemble DTOs in the service. Move these list queries/counts to database-side pagination before scaling to a large catalogue. The HTTP suite and both migrations also passed against a disposable database on local MySQL 8.0.46. Database lock failures return a retryable `503 WRITE_RETRY_REQUIRED`, distinct from `409 VERSION_CONFLICT`. No S3 service, browser proxy, remote deployment or Docker runtime has been verified by the backend worker. See the implementation report for exact local test evidence.
