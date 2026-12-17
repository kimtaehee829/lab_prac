# Document attachments backend

2026-12-18 KST. Scope is staging `implementation/backend/**` and this report. No C:/hnvWeb writes, Git operations, credentials/.env access, real MySQL operations, live service changes or V1/V2/V3 edits. Frontend report `DOCUMENT_ATTACHMENTS_FRONTEND.md` was read; DTO paths match its strict audience/ID checks.

## Current implementation

- Separate `domain/attachment/{controller,dto,entity,repository,service,storage}` and additive V4 metadata/news/theme junction tables.
- POST `/api/v1/admin/attachments` accepts exactly one multipart `file`, returns the fixed six-field DTO and 201. Size is checked before reading and the stream is bounded at 20 MiB plus one byte. Multipart limits are 20MB file / 21MB request; images retain explicit 5 MiB processing validation.
- File basename preserves Unicode and removes path prefixes; control/bidi characters, overlong names and disallowed extensions are rejected. Random UUID keys do not depend on filenames. Client MIME is ignored. Supported extensions: pdf/doc/docx/hwp/hwpx/xls/xlsx/csv/ppt/pptx/txt/odt/ods/odp.
- Structural validation uses Apache POI 6.0.1 POIFS for OLE streams, PDFBox 3.0.8 strict parsing, bounded ZIP inspection and secure XML parsing. Context7 `/apache/poi` and `/apache/pdfbox` APIs were consulted, and Maven availability was checked. ZIP limits: 2048 entries, 32 MiB per expanded entry, 100 MiB aggregate, 4 MiB per XML part, expansion ratio 100 above 1 MiB; central-directory completion, duplicates, traversal, executable/script entries and VBA are rejected. No extraction, rendering or execution. UTF-8/UTF-16 BOM/MS949 text is supported. HWP OLE version 5 and both common HWPX MIME signatures are recognized. This is structural validation, not malware scanning.
- News/theme requests accept optional `attachmentIds`; omitted/null PUT preserves associations and explicit [] detaches all. Create omission is empty. Live references are locked in ID order and request order retained. Duplicate/missing/deleted IDs reject atomically through existing version/relationship checks. Details return `attachments` with exact admin/public URLs. Existing links/images remain unchanged.
- Downloads perform normal admin/password checks or public reference visibility checks. A public file requires a nondeleted published news or visible theme; all absent/private/unlinked cases use 404. GET and HEAD use the same access checks. Downloads are attachment disposition with UTF-8 filename encoding, canonical MIME, content length, nosniff and no-store. Reads are bounded and storage errors become safe 503.
- Local files are outside the public `/media` tree. Production uses existing S3 configuration, an `attachments/` key prefix, private object ACL and server-mediated retrieval; no object URLs are exposed. External S3 runtime and bucket policies have not been verified. Operators must keep this prefix private and permit private ACL use; no bucket is made public by this code.
- Storage writes precede transactional metadata registration, so failed storage cannot produce successful metadata. Unreferenced uploads are intentionally retained; there is no automatic deletion or management API. A failed metadata commit after storage can leave an unregistered object; this limitation is explicit rather than deleting possibly shared files. Storage I/O is outside metadata transactions.

## Checkpoint and verification

**Completed 2026-12-18 by Claude after the Codex worker hit its usage limit.** The full H2 suite passes (65 tests: 47 HTTP, 5 document validator, 13 others; 0 failures) and `bootJar` succeeds. The first full run failed one test: reordering attachments returned 500 because the V4 junction primary keys were `(owner_id, attachment_id)`. They are now `(owner_id, position)`, as in the other junction tables. V4 has not been applied to the real database. See [DOCUMENT_ATTACHMENTS_INTEGRATION.md](DOCUMENT_ATTACHMENTS_INTEGRATION.md).

```powershell
$env:JAVA_HOME='C:/Program Files/Java/jdk-21.0.12'
.\gradlew.bat --gradle-user-home C:/Users/kimha/.gradle '-Dorg.gradle.jvmargs=-Dfile.encoding=COMPAT' compileJava --no-daemon
# Full validation:
.\gradlew.bat --gradle-user-home C:/Users/kimha/.gradle '-Dorg.gradle.jvmargs=-Dfile.encoding=COMPAT' test bootJar --no-daemon
```

Fixtures downloaded into backend test resources: actual HWP v5 from Apache Tika, actual HWPX from neolord0/hwpxlib, and actual DOC/DOCX/XLS/XLSX from Apache Tika, all Apache-2.0 projects. PPT/PPTX fixtures were added later from the same project. Covered by tests: sample compatibility, spoof/truncation/bomb bounds, download auth/visibility/HEAD/Unicode, old-client omission preservation and explicit detach, ordering, version conflicts, local roundtrip/storage failure, H2 migration. Not verified: real MySQL, S3 and Docker.
