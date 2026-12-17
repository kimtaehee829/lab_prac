# Structural validation fixtures

Apache-2.0 fixtures; see LICENSE-APACHE.txt. Downloaded 2026-12-18; not user documents.

- sample.doc/docx: Apache Tika testWORD.doc/docx.
- sample.xls/xlsx: Apache Tika testEXCEL.xls/xlsx.
- sample.ppt/pptx: Apache Tika testPPT.ppt/pptx.
- The above sources are at https://github.com/apache/tika/tree/main/tika-parsers/tika-parsers-standard/tika-parsers-standard-modules/tika-parser-microsoft-module/src/test/resources/test-documents .
- sample.hwp: testHWP_5.0.hwp at https://github.com/apache/tika/tree/main/tika-parsers/tika-parsers-standard/tika-parsers-standard-modules/tika-parser-miscoffice-module/src/test/resources/test-documents .
- sample.hwpx: ChangeTrack.hwpx at https://github.com/neolord0/hwpxlib/tree/main/testFile/reader_writer .

PDF samples are generated at test time with Apache PDFBox. ODF/hostile ZIP cases are constructed at test time, clearly separated from these real compatibility fixtures.
