package kr.ac.syu.hnv.domain.media.service;

import kr.ac.syu.hnv.domain.media.entity.StorageTask;
import kr.ac.syu.hnv.domain.media.repository.StorageTaskRepository;
import kr.ac.syu.hnv.global.common.EntityLocker;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** 정리 작업의 선점과 완료 기록. 각각 짧은 별도 트랜잭션이며 저장소를 호출하지 않는다. */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.REQUIRES_NEW)
public class StorageClaimService {

    private final StorageTaskRepository storageTaskRepository;
    private final EntityLocker entityLocker;
    private final Clock clock;

    public record Claim(long taskId, String storageKey, String token) {
    }

    public Optional<Claim> claimNext() {
        Instant now = clock.instant();
        return storageTaskRepository.findFirstByNextAttemptLessThanEqualOrderByNextAttemptAscIdAsc(now)
                .filter(task -> !task.getNextAttempt().isAfter(now))
                .map(task -> {
                    String token = UUID.randomUUID().toString();
                    task.claim(token, now);
                    return new Claim(task.getId(), task.getStorageKey(), token);
                });
    }

    /** 선점이 다른 작업으로 넘어갔으면 무시한다. */
    public void complete(Claim claim, boolean deleted) {
        StorageTask task = entityLocker.lock(StorageTask.class, claim.taskId());
        if (task == null || !task.isClaimedBy(claim.token())) {
            return;
        }
        if (deleted) {
            storageTaskRepository.delete(task);
        } else {
            task.retryLater(clock.instant());
        }
    }
}
