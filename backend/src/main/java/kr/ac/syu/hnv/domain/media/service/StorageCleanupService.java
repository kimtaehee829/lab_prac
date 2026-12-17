package kr.ac.syu.hnv.domain.media.service;

import kr.ac.syu.hnv.domain.media.entity.StorageTask;
import kr.ac.syu.hnv.domain.media.repository.StorageTaskRepository;
import kr.ac.syu.hnv.domain.media.storage.ImageStorage;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/** 실패한 업로드와 삭제된 이미지의 파일을 저장소에서 지운다. */
@Service
@RequiredArgsConstructor
public class StorageCleanupService {

    private static final int BATCH_SIZE = 10;

    private final StorageTaskRepository storageTaskRepository;
    private final StorageClaimService storageClaimService;
    private final ImageStorage imageStorage;
    private final Clock clock;

    /** 업로드가 중간에 끊겨도 파일이 남지 않도록, 업로드 전에 1시간 뒤의 정리 작업을 따로 커밋한다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public long prepareUpload(String key) {
        Instant now = clock.instant();
        return storageTaskRepository.save(new StorageTask(key, now, now.plusSeconds(3600))).getId();
    }

    /** 저장소 호출은 트랜잭션 밖에서 한다. 완료 기록이 실패하면 선점이 끝난 뒤 다시 시도된다. */
    @Scheduled(fixedDelayString = "${hnv.storage.retry-delay-ms:10000}",
            initialDelayString = "${hnv.storage.initial-delay-ms:10000}")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void cleanUp() {
        for (int i = 0; i < BATCH_SIZE; i++) {
            StorageClaimService.Claim claim = storageClaimService.claimNext().orElse(null);
            if (claim == null) {
                return;
            }
            storageClaimService.complete(claim, deleteFile(claim.storageKey()));
        }
    }

    private boolean deleteFile(String key) {
        try {
            imageStorage.delete(key);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
