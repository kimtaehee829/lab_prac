package kr.ac.syu.hnv.domain.attachment.service;

import kr.ac.syu.hnv.global.exception.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import static org.assertj.core.api.Assertions.*;

public class DocumentValidatorTests {
    final DocumentValidator validator = new DocumentValidator();
    public static byte[] sample(String extension) throws IOException {
        try (var input = DocumentValidatorTests.class.getResourceAsStream("/documents/sample." + extension)) {
            if (input == null) throw new IOException("Fixture missing"); return input.readAllBytes();
        }
    }
    public static byte[] pdf() throws IOException {
        try (var document = new PDDocument(); var output = new ByteArrayOutputStream()) {
            document.addPage(new PDPage()); document.save(output); return output.toByteArray();
        }
    }
    public static byte[] zip(Map<String, byte[]> entries) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            for(var entry:entries.entrySet()) {zip.putNextEntry(new ZipEntry(entry.getKey()));zip.write(entry.getValue());zip.closeEntry();}
        }
        return bytes.toByteArray();
    }
    DocumentValidator.Validated check(String name, byte[] bytes) {return validator.validate(new MockMultipartFile("file",name,"application/x-fake",bytes));}

    @Test void recognizesRealOfficeAndHangulSamplesRatherThanClientMime() throws Exception {
        for(String ext:List.of("doc","docx","xls","xlsx","ppt","pptx","hwp","hwpx")) {
            var result=check("한글 문서."+ext,sample(ext));
            assertThat(result.extension()).isEqualTo(ext);assertThat(result.fileName()).isEqualTo("한글 문서."+ext);
            assertThat(result.contentType()).isNotEqualTo("application/x-fake");assertThat(result.bytes()).isEqualTo(sample(ext));
        }
        assertThat(check("report.pdf",pdf()).contentType()).isEqualTo("application/pdf");
        assertThat(check("report.csv","이름,값\n가,1\n".getBytes(StandardCharsets.UTF_8)).contentType()).isEqualTo("text/csv");
        assertThat(check("report.txt","문서 내용".getBytes("MS949")).contentType()).isEqualTo("text/plain");
        assertThat(check("report.txt","문서 내용".getBytes(StandardCharsets.UTF_16)).contentType()).isEqualTo("text/plain");
        assertThat(check("C:\\fakepath\\한글.pdf",pdf()).fileName()).isEqualTo("한글.pdf");
    }
    @Test void acceptsBoundedOdfContainersWithMatchingMimeAndContent() throws Exception {
        for(String pair:List.of("odt:text","ods:spreadsheet","odp:presentation")) {
            String[] parts=pair.split(":");
            var entries=new LinkedHashMap<String,byte[]>();
            entries.put("mimetype",("application/vnd.oasis.opendocument."+parts[1]).getBytes(StandardCharsets.US_ASCII));
            entries.put("content.xml","<office:document-content xmlns:office='urn:oasis:names:tc:opendocument:xmlns:office:1.0'><office:body/></office:document-content>".getBytes());
            entries.put("META-INF/manifest.xml","<manifest:manifest xmlns:manifest='urn:oasis:names:tc:opendocument:xmlns:manifest:1.0'/>".getBytes());
            assertThat(check("sample."+parts[0],zip(entries)).extension()).isEqualTo(parts[0]);
        }
    }
    @Test void rejectsSpoofingTruncationActiveExtensionsAndUnsafeNames() throws Exception {
        for(String ext:List.of("pdf","doc","docx","hwp","hwpx","xls","xlsx","ppt","pptx","odt","ods","odp")) {
            assertThatThrownBy(()->check("fake."+ext,"Hello document".getBytes())).isInstanceOf(CustomException.class);
        }
        for(String ext:List.of("html","exe","zip","docm","xlsm","pptm","js","bat")) {
            assertThatThrownBy(()->check("fake."+ext,pdf())).isInstanceOf(CustomException.class);
        }
        for(String name:List.of("a\r\nX-Header: bad.pdf","evil\u202E.pdf",".pdf","a".repeat(256)+".pdf")) {
            assertThatThrownBy(()->check(name,pdf())).isInstanceOf(CustomException.class);
        }
        assertThatThrownBy(()->check("fake.docx",sample("xlsx"))).isInstanceOf(CustomException.class);
        assertThatThrownBy(()->check("fake.hwp",sample("doc"))).isInstanceOf(CustomException.class);
        assertThatThrownBy(()->check("fake.pdf","%PDF-1.7\n%%EOF".getBytes())).isInstanceOf(CustomException.class);
        byte[] docx=sample("docx"); assertThatThrownBy(()->check("short.docx",Arrays.copyOf(docx,docx.length-22))).isInstanceOf(CustomException.class);
        assertThatThrownBy(()->check("fake.txt","<html><script>evil</script></html>".getBytes())).isInstanceOf(CustomException.class);
        assertThatThrownBy(()->check("fake.txt",new byte[]{0,1,2,3})).isInstanceOf(CustomException.class);
    }
    @Test void safelyRejectsContainerBombsTraversalAndXmlEntities() throws Exception {
        var bomb=new LinkedHashMap<String,byte[]>(); bomb.put("huge.bin",new byte[2*1024*1024]);
        assertThatThrownBy(()->check("bomb.docx",zip(bomb))).isInstanceOf(CustomException.class);
        assertThatThrownBy(()->check("traverse.docx",zip(Map.of("../word/document.xml","x".getBytes())))).isInstanceOf(CustomException.class);
        assertThatThrownBy(()->check("xxe.docx",zip(Map.of("[Content_Types].xml","<!DOCTYPE a [<!ENTITY e SYSTEM 'file:///never-read'>]><Types>&e;</Types>".getBytes())))).isInstanceOf(CustomException.class);
        var many=new LinkedHashMap<String,byte[]>();for(int i=0;i<2049;i++)many.put("part"+i,new byte[]{1});
        assertThatThrownBy(()->check("many.docx",zip(many))).isInstanceOf(CustomException.class);
        assertThatThrownBy(()->check("macro.docx",zip(Map.of("word/vbaProject.bin",new byte[]{1})))).isInstanceOf(CustomException.class);
    }
    @Test void sizeIsCheckedBeforeOpeningOrFullyReadingBytes() {
        var oversized=new MockMultipartFile("file","large.txt","text/plain",new byte[]{1}) {
            @Override public long getSize(){return (long)DocumentValidator.MAX_BYTES+1;}
            @Override public InputStream getInputStream(){throw new AssertionError("Oversized bytes must not be read");}
        };
        assertThatThrownBy(()->validator.validate(oversized)).isInstanceOf(CustomException.class)
                .extracting(e->((CustomException)e).getErrorCode()).isEqualTo(ErrorCode.UPLOAD_TOO_LARGE);
        var misreported=new MockMultipartFile("file","large.txt","text/plain",new byte[]{1}) {
            @Override public InputStream getInputStream(){return new ByteArrayInputStream(new byte[DocumentValidator.MAX_BYTES+1]);}
        };
        assertThatThrownBy(()->validator.validate(misreported)).isInstanceOf(CustomException.class)
                .extracting(e->((CustomException)e).getErrorCode()).isEqualTo(ErrorCode.UPLOAD_TOO_LARGE);
        byte[] boundary=new byte[DocumentValidator.MAX_BYTES];Arrays.fill(boundary,(byte)'a');
        assertThat(check("boundary.txt",boundary).bytes()).hasSize(DocumentValidator.MAX_BYTES);
    }
}
