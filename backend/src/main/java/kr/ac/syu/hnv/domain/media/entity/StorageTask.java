package kr.ac.syu.hnv.domain.media.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** 저장소에서 지워야 할 파일. 업로드 전에 미리 기록하고, 업로드가 성공하면 같은 트랜잭션에서 지운다. */
@Entity
@Getter
@Table(name = "storage_task")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StorageTask {

    private static final long CLAIM_SECONDS = 300;
    private static final long MAX_RETRY_SECONDS = 86_400;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String storageKey;

    private int attempts;

    private Instant nextAttempt;

    private Instant createdAt;

    private Instant cleanupStartedAt;

    @Column(length = 36)
    private String claimToken;

    private Instant claimUntil;

    public StorageTask(String storageKey, Instant now, Instant nextAttempt) {
        this.storageKey = storageKey;
        this.createdAt = now;
        this.nextAttempt = nextAttempt;
    }

    /** 정리가 한 번이라도 시작된 파일은 다시 공개하지 않는다. */
    public boolean canCompleteUpload(String key) {
        return cleanupStartedAt == null && storageKey.equals(key);
    }

    public void claim(String token, Instant now) {
        if (cleanupStartedAt == null) {
            cleanupStartedAt = now;
        }
        claimToken = token;
        claimUntil = now.plusSeconds(CLAIM_SECONDS);
        nextAttempt = claimUntil;
    }

    public boolean isClaimedBy(String token) {
        return token.equals(claimToken);
    }

    public void retryLater(Instant now) {
        attempts++;
        nextAttempt = now.plusSeconds(Math.min(MAX_RETRY_SECONDS, 30L << Math.min(attempts, 10)));
        claimToken = null;
        claimUntil = null;
    }
}
