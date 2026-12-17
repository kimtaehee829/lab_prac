package kr.ac.syu.hnv.domain.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** 로그인 실패 횟수. 키는 IP 또는 로그인 ID+IP의 해시이며, "mutex" 행은 전체 잠금용이다. */
@Entity
@Getter
@Table(name = "login_attempt")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LoginAttempt {

    private static final long WINDOW_SECONDS = 900;

    @Id
    @Column(length = 64)
    private String bucketKey;

    private Instant windowStart;

    private int failures;

    private Instant blockedUntil;

    public LoginAttempt(String bucketKey, Instant now) {
        this.bucketKey = bucketKey;
        this.windowStart = now;
    }

    public boolean isBlocked(Instant now) {
        return blockedUntil != null && now.isBefore(blockedUntil);
    }

    /** 차단이 끝났거나 집계 시간이 지났으면 새로 센다. */
    public void refresh(Instant now) {
        if (isBlocked(now)) {
            return;
        }
        if (windowStart == null || blockedUntil != null || !now.isBefore(windowStart.plusSeconds(WINDOW_SECONDS))) {
            reset(now);
        }
    }

    public void recordFailure(int limit, Instant now) {
        failures++;
        if (failures >= limit) {
            blockedUntil = now.plusSeconds(WINDOW_SECONDS);
        }
    }

    public void reset(Instant now) {
        windowStart = now;
        failures = 0;
        blockedUntil = null;
    }
}
