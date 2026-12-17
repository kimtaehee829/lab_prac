package kr.ac.syu.hnv.domain.media.repository;

import kr.ac.syu.hnv.domain.media.entity.StorageTask;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.Instant;
import java.util.Optional;

public interface StorageTaskRepository extends JpaRepository<StorageTask, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StorageTask> findFirstByNextAttemptLessThanEqualOrderByNextAttemptAscIdAsc(Instant now);
}
