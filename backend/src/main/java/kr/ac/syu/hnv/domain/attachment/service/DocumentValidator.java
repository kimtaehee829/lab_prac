package kr.ac.syu.hnv.domain.attachment.service;

import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdfparser.PDFParser;
import org.apache.poi.poifs.filesystem.*;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.w3c.dom.Document;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.zip.ZipInputStream;

/** Bounded structural identification, without rendering, extraction to disk or executing documents. */
@Component
public class DocumentValidator {
    public static final int MAX_BYTES = 20 * 1024 * 1024;
    private static final long MAX_EXPANDED = 100L * 1024 * 1024;
    private static final int MAX_ENTRY = 32 * 1024 * 1024;
    private static final int MAX_XML = 4 * 1024 * 1024;
    private static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("pdf", "application/pdf"), Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("hwp", "application/x-hwp"), Map.entry("hwpx", "application/hwp+zip"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("csv", "text/csv"), Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("txt", "text/plain"), Map.entry("odt", "application/vnd.oasis.opendocument.text"),
            Map.entry("ods", "application/vnd.oasis.opendocument.spreadsheet"),
            Map.entry("odp", "application/vnd.oasis.opendocument.presentation"));
    private final Semaphore permits = new Semaphore(1);
    public record Validated(String fileName, String extension, String contentType, byte[] bytes) { }

    public Validated validate(MultipartFile file) {
        if (file.isEmpty()) throw invalid();
        if (file.getSize() > MAX_BYTES) throw tooLarge();
        String name = safeName(file.getOriginalFilename());
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!TYPES.containsKey(extension)) throw invalid();
        if (!permits.tryAcquire()) throw new CustomException(ErrorCode.STORAGE_UNAVAILABLE, "Another document is being validated. Retry shortly.");
        try (var input = file.getInputStream()) {
            byte[] bytes = input.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) throw tooLarge();
            if (bytes.length == 0) throw invalid();
            switch (extension) {
                case "pdf" -> {
                    if (!new String(bytes, 0, Math.min(bytes.length, 8), StandardCharsets.US_ASCII).startsWith("%PDF-")) throw invalid();
                    try (var source = new RandomAccessReadBuffer(bytes); var pdf = new PDFParser(source).parse(false)) {
                        if (pdf.isEncrypted() || pdf.getNumberOfPages() < 1) throw invalid();
                    }
                }
                case "doc", "xls", "ppt", "hwp" -> validateOle(bytes, extension);
                case "txt", "csv" -> validateText(bytes);
                default -> validateZip(bytes, extension);
            }
            return new Validated(name, extension, TYPES.get(extension), bytes);
        } catch (CustomException e) { throw e; }
        catch (Exception e) { throw invalid(); }
        finally { permits.release(); }
    }

    private static String safeName(String original) {
        if (original == null || original.codePoints().anyMatch(c -> Character.isISOControl(c) || Character.getType(c) == Character.FORMAT)) throw invalid();
        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).strip();
        if (name.isBlank() || name.length() > 255 || name.lastIndexOf('.') <= 0 || name.endsWith(".")) throw invalid();
        return name;
    }

    private static void validateOle(byte[] bytes, String extension) throws Exception {
        try (var fs = new POIFSFileSystem(new ByteArrayInputStream(bytes))) {
            DirectoryEntry root = fs.getRoot();
            inspectOle(root, new int[]{0}, 0);
            switch (extension) {
                case "hwp" -> {
                    byte[] header = stream(root, "FileHeader");
                    if (header.length < 256 || !new String(header, 0, 17, StandardCharsets.US_ASCII).equals("HWP Document File")
                            || header[35] != 5 || !root.hasEntry("DocInfo") || !root.hasEntry("BodyText")) throw invalid();
                    DirectoryEntry body = (DirectoryEntry) root.getEntry("BodyText");
                    if (!body.hasEntry("Section0") || stream(body, "Section0").length == 0 || stream(root, "DocInfo").length == 0) throw invalid();
                }
                case "doc" -> {
                    byte[] word = stream(root, "WordDocument");
                    if (word.length < 32 || (word[0] & 255) != 0xEC || (word[1] & 255) != 0xA5
                            || (!root.hasEntry("0Table") && !root.hasEntry("1Table"))) throw invalid();
                }
                case "xls" -> {
                    byte[] workbook = stream(root, root.hasEntry("Workbook") ? "Workbook" : "Book");
                    if (workbook.length < 12 || (workbook[0] & 255) != 9 || !Set.of(0, 2, 4, 8).contains(workbook[1] & 255)) throw invalid();
                    int position = 0; boolean eof = false;
                    while (position + 4 <= workbook.length) {
                        int tag = (workbook[position] & 255) | ((workbook[position + 1] & 255) << 8);
                        int length = (workbook[position + 2] & 255) | ((workbook[position + 3] & 255) << 8);
                        position += 4 + length;
                        if (position > workbook.length) throw invalid();
                        if (tag == 10) eof = true;
                    }
                    if (!eof) throw invalid();
                }
                case "ppt" -> {
                    byte[] presentation = stream(root, "PowerPoint Document");
                    if (presentation.length < 16 || !root.hasEntry("Current User") || stream(root, "Current User").length < 16) throw invalid();
                    long recordLength = Integer.toUnsignedLong(ByteBuffer.wrap(presentation, 4, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt());
                    if (recordLength > presentation.length - 8) throw invalid();
                }
                default -> throw invalid();
            }
        }
    }

    private static void inspectOle(DirectoryEntry directory, int[] count, int depth) throws Exception {
        if (depth > 32) throw invalid();
        for (Entry entry : directory) {
            if (++count[0] > 2048) throw invalid();
            String name = entry.getName().toLowerCase(Locale.ROOT);
            if (name.contains("vba") || name.equals("macros") || name.equals("encryptedpackage")) throw invalid();
            if (entry.isDirectoryEntry()) inspectOle((DirectoryEntry) entry, count, depth + 1);
            else if (((DocumentEntry) entry).getSize() > MAX_BYTES) throw invalid();
        }
    }
    private static byte[] stream(DirectoryEntry directory, String name) throws Exception {
        try (var input = new DocumentInputStream((DocumentEntry) directory.getEntry(name))) {
            byte[] data = input.readNBytes(MAX_BYTES + 1);
            if (data.length > MAX_BYTES) throw invalid();
            return data;
        }
    }

    private static void validateZip(byte[] bytes, String extension) throws Exception {
        // Require the central directory/end record, not merely a PK local-header prefix.
        int end = -1;
        for (int i = bytes.length - 22; i >= Math.max(0, bytes.length - 65557); i--) {
            if (u32(bytes, i) == 0x06054b50L && i + 22 + u16(bytes, i + 20) == bytes.length) { end = i; break; }
        }
        if (end < 0 || u16(bytes, end + 4) != 0 || u16(bytes, end + 6) != 0
                || u16(bytes, end + 8) != u16(bytes, end + 10)) throw invalid();
        int expectedEntries = u16(bytes, end + 10);
        if (expectedEntries < 1 || expectedEntries > 2048 || u32(bytes, end + 12) + u32(bytes, end + 16) != end) throw invalid();
        var parts = new HashMap<String, byte[]>(); var names = new HashSet<String>();
        long total = 0; int entries = 0;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                String name = entry.getName(); String lower = name.toLowerCase(Locale.ROOT);
                if (++entries > 2048 || !names.add(name) || name.length() > 512 || name.startsWith("/") || name.contains("\\")
                        || Arrays.asList(name.split("/")).contains("..") || name.contains(":")
                        || lower.contains("vbaproject") || lower.matches(".*\\.(exe|dll|js|vbs|bat|cmd|ps1|html?|jar|hta|msi)$")) throw invalid();
                boolean xml = lower.endsWith(".xml") || lower.endsWith(".rels") || lower.endsWith(".hpf");
                boolean retain = xml || name.equals("mimetype");
                var output = retain ? new ByteArrayOutputStream() : null;
                byte[] buffer = new byte[8192]; int length; int size = 0;
                while ((length = zip.read(buffer)) != -1) {
                    size += length; total += length;
                    if (size > MAX_ENTRY || total > MAX_EXPANDED || (xml && size > MAX_XML)
                            || (total > 1024 * 1024 && total > bytes.length * 100L)) throw invalid();
                    if (retain) output.write(buffer, 0, length);
                }
                if (retain) {
                    byte[] data = output.toByteArray();
                    if (xml) parseXml(data);
                    parts.put(name, data);
                }
                zip.closeEntry();
            }
        }
        if (entries != expectedEntries) throw invalid();
        switch (extension) {
            case "docx", "xlsx", "pptx" -> {
                String path = switch (extension) { case "docx" -> "word/document.xml"; case "xlsx" -> "xl/workbook.xml"; default -> "ppt/presentation.xml"; };
                String rootName = switch (extension) { case "docx" -> "document"; case "xlsx" -> "workbook"; default -> "presentation"; };
                String mainType = switch (extension) {
                    case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml";
                    case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml";
                    default -> "application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml";
                };
                Document types = parseXml(require(parts, "[Content_Types].xml"));
                if (!"Types".equals(types.getDocumentElement().getLocalName())) throw invalid();
                boolean main = false;
                var overrides = types.getElementsByTagNameNS("*", "Override");
                for (int i = 0; i < overrides.getLength(); i++) {
                    var item = (org.w3c.dom.Element) overrides.item(i);
                    String type = item.getAttribute("ContentType");
                    if (type.toLowerCase(Locale.ROOT).contains("macroenabled") || type.toLowerCase(Locale.ROOT).contains("vba")) throw invalid();
                    if (item.getAttribute("PartName").equals("/" + path) && type.equals(mainType)) main = true;
                }
                if (!main || !rootName.equals(parseXml(require(parts, path)).getDocumentElement().getLocalName())) throw invalid();
                if (!"Relationships".equals(parseXml(require(parts, "_rels/.rels")).getDocumentElement().getLocalName())) throw invalid();
            }
            case "hwpx" -> {
                String mime = new String(require(parts, "mimetype"), StandardCharsets.US_ASCII).strip();
                if (!Set.of("application/hwp+zip", "application/vnd.hancom.hwpx").contains(mime)) throw invalid();
                if (!"HCFVersion".equals(parseXml(require(parts, "version.xml")).getDocumentElement().getLocalName())) throw invalid();
                if (!"head".equals(parseXml(require(parts, "Contents/header.xml")).getDocumentElement().getLocalName())
                        || !"sec".equals(parseXml(require(parts, "Contents/section0.xml")).getDocumentElement().getLocalName())) throw invalid();
                require(parts, "Contents/content.hpf");
            }
            case "odt", "ods", "odp" -> {
                if (!TYPES.get(extension).equals(new String(require(parts, "mimetype"), StandardCharsets.US_ASCII).strip())) throw invalid();
                if (!"document-content".equals(parseXml(require(parts, "content.xml")).getDocumentElement().getLocalName())) throw invalid();
                require(parts, "META-INF/manifest.xml");
            }
            default -> throw invalid();
        }
    }

    private static Document parseXml(byte[] bytes) throws Exception {
        var factory = DocumentBuilderFactory.newInstance(); factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, ""); factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false); factory.setExpandEntityReferences(false);
        var builder = factory.newDocumentBuilder();
        builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler() {
            @Override public void fatalError(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException { throw e; }
            @Override public void error(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException { throw e; }
        });
        return builder.parse(new ByteArrayInputStream(bytes));
    }
    private static byte[] require(Map<String, byte[]> parts, String name) {
        byte[] data = parts.get(name); if (data == null || data.length == 0) throw invalid(); return data;
    }
    private static int u16(byte[] bytes, int offset) { return (bytes[offset] & 255) | ((bytes[offset + 1] & 255) << 8); }
    private static long u32(byte[] bytes, int offset) { return Integer.toUnsignedLong(ByteBuffer.wrap(bytes, offset, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).getInt()); }

    private static void validateText(byte[] bytes) throws Exception {
        String text;
        try { text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString(); }
        catch (CharacterCodingException e) {
            Charset charset = bytes.length >= 2 && ((bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE) || (bytes[0] == (byte) 0xFE && bytes[1] == (byte) 0xFF))
                    ? StandardCharsets.UTF_16 : Charset.forName("MS949");
            text = charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        }
        if (text.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')) throw invalid();
        String prefix = text.replace("\uFEFF", "").stripLeading().toLowerCase(Locale.ROOT);
        if (prefix.isBlank() || prefix.startsWith("<") || prefix.startsWith("#!") || prefix.startsWith("%pdf-") || prefix.startsWith("mz")) throw invalid();
    }
    private static CustomException invalid() { return CustomException.invalid("The document type or structure is unsupported or invalid."); }
    private static CustomException tooLarge() { return new CustomException(ErrorCode.UPLOAD_TOO_LARGE, "The maximum document size is 20 MiB."); }
}
