package kr.ac.syu.hnv.domain.media.service;

import kr.ac.syu.hnv.domain.media.dto.AdminMediaDetailResponse;
import kr.ac.syu.hnv.domain.media.dto.AdminMediaResponse;
import kr.ac.syu.hnv.domain.media.dto.MediaUpdateRequest;
import kr.ac.syu.hnv.domain.media.dto.MediaUsageResponse;
import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.media.entity.StorageTask;
import kr.ac.syu.hnv.domain.media.repository.MediaRepository;
import kr.ac.syu.hnv.domain.media.repository.StorageTaskRepository;
import kr.ac.syu.hnv.global.common.ContentFinder;
import kr.ac.syu.hnv.global.common.EntityLocker;
import kr.ac.syu.hnv.global.common.PageResponse;
import kr.ac.syu.hnv.global.common.SearchParams;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
@Transactional
@RequiredArgsConstructor
public class MediaService {

    private final MediaRepository mediaRepository;
    private final StorageTaskRepository storageTaskRepository;
    private final MediaUsageService mediaUsageService;
    private final ContentFinder contentFinder;
    private final EntityLocker entityLocker;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<AdminMediaResponse> search(String q, Boolean inUse, int page, int size) {
        String keyword = SearchParams.keyword(q);
        List<AdminMediaResponse> items = mediaRepository.findAllByDeletedAtIsNullOrderByIdDesc().stream()
                .filter(media -> SearchParams.matches(keyword, media.getAltText(), media.getSourceCredit()))
                .map(this::toResponse)
                .filter(media -> inUse == null || inUse == media.inUse())
                .toList();
        return PageResponse.of(items, page, size);
    }

    @Transactional(readOnly = true)
    public AdminMediaDetailResponse getDetail(String id) {
        Media media = contentFinder.find(Media.class, id);
        return AdminMediaDetailResponse.of(media, mediaUsageService.findUsages(media));
    }

    /** 저장소 업로드가 끝난 이미지를 등록한다. 정리 작업을 같은 트랜잭션에서 취소해야 파일이 지워지지 않는다. */
    public AdminMediaResponse completeUpload(long taskId, Media media) {
        StorageTask task = entityLocker.lock(StorageTask.class, taskId);
        if (task == null || !task.canCompleteUpload(media.getStorageKey())) {
            throw new CustomException(ErrorCode.STORAGE_UNAVAILABLE, "Upload cleanup has already begun. Upload again.");
        }
        mediaRepository.save(media);
        storageTaskRepository.delete(task);
        mediaRepository.flush();
        return toResponse(media);
    }

    public AdminMediaResponse update(String id, MediaUpdateRequest request) {
        Media media = contentFinder.findForUpdate(Media.class, id);
        media.requireVersion(request.version());
        media.describe(request.altText(), request.sourceCredit(), clock.instant());
        mediaRepository.flush();
        return toResponse(media);
    }

    /** 이미지 행을 먼저 잠근 뒤 사용처를 확인해, 동시에 연결되는 경우를 막는다. */
    public void delete(String id, long version) {
        Media media = contentFinder.findForUpdate(Media.class, id);
        media.requireVersion(version);
        List<MediaUsageResponse> usages = mediaUsageService.findUsages(media);
        if (!usages.isEmpty()) {
            throw new CustomException(ErrorCode.MEDIA_IN_USE, "This image is used by content.", usages);
        }
        Instant now = clock.instant();
        media.markDeleted(now);
        storageTaskRepository.save(new StorageTask(media.getStorageKey(), now, now));
        mediaRepository.flush();
    }

    private AdminMediaResponse toResponse(Media media) {
        return AdminMediaResponse.of(media, !mediaUsageService.findUsages(media).isEmpty());
    }
}
