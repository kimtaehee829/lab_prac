package kr.ac.syu.hnv.domain.media.service;

import kr.ac.syu.hnv.domain.admin.service.AdminAccountService;
import kr.ac.syu.hnv.domain.media.dto.AdminMediaResponse;
import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.media.storage.ImageStorage;
import kr.ac.syu.hnv.global.security.AdminPrincipal;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.util.UUID;

/** 업로드 순서를 관리한다. 외부 저장소 호출이 있으므로 전체를 트랜잭션으로 묶지 않는다. */
@Service
@RequiredArgsConstructor
public class MediaUploadService {

    private final ImageProcessor imageProcessor;
    private final ImageStorage imageStorage;
    private final StorageCleanupService storageCleanupService;
    private final MediaService mediaService;
    private final AdminAccountService adminAccountService;
    private final Clock clock;

    public AdminMediaResponse upload(MultipartFile file, String altText, String sourceCredit, AdminPrincipal principal) {
        ImageProcessor.CleanImage image = imageProcessor.process(file);
        String key = UUID.randomUUID() + "." + image.extension();
        long taskId = storageCleanupService.prepareUpload(key);
        imageStorage.put(key, image.bytes(), image.contentType());
        Media media = Media.builder()
                .storageKey(key)
                .url(imageStorage.url(key))
                .contentType(image.contentType())
                .sizeBytes(image.bytes().length)
                .width(image.width())
                .height(image.height())
                .altText(altText)
                .sourceCredit(sourceCredit)
                .uploadedBy(adminAccountService.requireCurrent(principal))
                .now(clock.instant())
                .build();
        return mediaService.completeUpload(taskId, media);
    }
}
