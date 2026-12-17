package kr.ac.syu.hnv.domain.media.controller;

import kr.ac.syu.hnv.domain.media.dto.AdminMediaDetailResponse;
import kr.ac.syu.hnv.domain.media.dto.AdminMediaResponse;
import kr.ac.syu.hnv.domain.media.dto.MediaUpdateRequest;
import kr.ac.syu.hnv.domain.media.service.MediaService;
import kr.ac.syu.hnv.domain.media.service.MediaUploadService;
import kr.ac.syu.hnv.global.common.PageResponse;
import kr.ac.syu.hnv.global.security.AdminPrincipal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin/media")
public class AdminMediaController {

    private final MediaService mediaService;
    private final MediaUploadService mediaUploadService;

    @GetMapping
    public PageResponse<AdminMediaResponse> search(@RequestParam(required = false) String q,
                                                   @RequestParam(required = false) Boolean inUse,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "12") int size) {
        return mediaService.search(q, inUse, page, size);
    }

    @GetMapping("/{id}")
    public AdminMediaDetailResponse getDetail(@PathVariable String id) {
        return mediaService.getDetail(id);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AdminMediaResponse> upload(@AuthenticationPrincipal AdminPrincipal principal,
                                                     @RequestParam MultipartFile file,
                                                     @RequestParam(defaultValue = "") @Size(max = 300) String altText,
                                                     @RequestParam(defaultValue = "") @Size(max = 500) String sourceCredit) {
        AdminMediaResponse created = mediaUploadService.upload(file, altText, sourceCredit, principal);
        return ResponseEntity.created(URI.create("/api/v1/admin/media/" + created.media().id())).body(created);
    }

    @PutMapping("/{id}")
    public AdminMediaResponse update(@PathVariable String id, @RequestBody @Valid MediaUpdateRequest request) {
        return mediaService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id, @RequestParam long version) {
        mediaService.delete(id, version);
        return ResponseEntity.noContent().build();
    }
}
