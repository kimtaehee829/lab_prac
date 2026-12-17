package kr.ac.syu.hnv.domain.attachment.controller;

import kr.ac.syu.hnv.domain.attachment.dto.AttachmentResponse;
import kr.ac.syu.hnv.domain.attachment.service.AttachmentService;
import kr.ac.syu.hnv.domain.attachment.service.AttachmentUploadService;
import kr.ac.syu.hnv.domain.attachment.storage.AttachmentStorage;
import kr.ac.syu.hnv.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import java.net.URI;
import java.nio.charset.StandardCharsets;

@RestController
@RequiredArgsConstructor
public class AttachmentController {
    private final AttachmentService attachments;
    private final AttachmentUploadService uploads;
    private final AttachmentStorage storage;

    @PostMapping(value = "/api/v1/admin/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AttachmentResponse> upload(MultipartHttpServletRequest request) {
        var files = request.getMultiFileMap();
        if (files.size() != 1 || !files.containsKey("file") || files.get("file").size() != 1) {
            throw CustomException.invalid("Upload exactly one document in the file field.");
        }
        var response = uploads.upload(files.getFirst("file"));
        return ResponseEntity.created(URI.create(response.downloadUrl())).body(response);
    }

    @GetMapping("/api/v1/admin/attachments/{id}/download")
    public ResponseEntity<byte[]> adminDownload(@PathVariable String id) { return download(id, false); }

    @GetMapping("/api/v1/public/attachments/{id}/download")
    public ResponseEntity<byte[]> publicDownload(@PathVariable String id) { return download(id, true); }

    private ResponseEntity<byte[]> download(String id, boolean publicAccess) {
        var attachment = attachments.resolve(id, publicAccess);
        byte[] bytes = storage.read(attachment.getStorageKey());
        if (bytes.length != attachment.getSizeBytes()) throw AttachmentStorage.unavailable();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(attachment.getFileName(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(attachment.getContentType())).contentLength(bytes.length).body(bytes);
    }
}
