package kr.ac.syu.hnv.domain.auth.service;

import kr.ac.syu.hnv.domain.auth.entity.LoginAttempt;
import kr.ac.syu.hnv.domain.auth.repository.LoginAttemptRepository;
import kr.ac.syu.hnv.global.common.EntityLocker;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** 로그인 실패 제한. 여러 서버에서도 정확하도록 모든 판정을 mutex 행 잠금 안에서 한다. */
@Service
@Transactional
@RequiredArgsConstructor
public class LoginAttemptService {

    public static final long MAX_BUCKETS = 10_000;

    private static final String MUTEX_KEY = "mutex";
    private static final int ACCOUNT_LIMIT = 5;
    private static final int ADDRESS_LIMIT = 30;
    private static final Limit CLEANUP_BATCH = Limit.of(500);

    private final LoginAttemptRepository loginAttemptRepository;
    private final EntityLocker entityLocker;
    private final Clock clock;

    /** 한 요청이 쓰는 ID+IP 기록과 IP 기록. */
    public record Attempt(LoginAttempt account, LoginAttempt address) {
    }

    public void lockAll() {
        entityLocker.lock(LoginAttempt.class, MUTEX_KEY);
    }

    /** 시도를 시작한다. 제한 중이면 비어 있으며, 차단된 IP는 새 행을 만들지 않는다. */
    public Optional<Attempt> begin(String loginId, String ip) {
        lockAll();
        String addressKey = hash("ip:" + ip);
        LoginAttempt address = load(addressKey, addressKey);
        if (isBlocked(address)) {
            return Optional.empty();
        }
        LoginAttempt account = load(hash("pair:" + loginId.toLowerCase(Locale.ROOT) + ":" + ip), addressKey);
        if (isBlocked(account)) {
            return Optional.empty();
        }
        return Optional.of(new Attempt(account, address));
    }

    public void recordFailure(Attempt attempt) {
        attempt.account().recordFailure(ACCOUNT_LIMIT, clock.instant());
        attempt.address().recordFailure(ADDRESS_LIMIT, clock.instant());
    }

    public void recordSuccess(Attempt attempt) {
        attempt.account().reset(clock.instant());
    }

    @Scheduled(fixedDelayString = "${hnv.auth.cleanup-delay-ms:300000}", initialDelay = 300000)
    public int deleteExpired() {
        lockAll();
        return deleteExpiredLocked();
    }

    /** 기록이 가득 찼고 모두 차단 중이면 null을 반환해 새 시도를 거부한다. */
    private LoginAttempt load(String key, String keyInUse) {
        Instant now = clock.instant();
        LoginAttempt attempt = loginAttemptRepository.findById(key).orElse(null);
        if (attempt == null) {
            if (isFull() && !makeRoom(keyInUse)) {
                return null;
            }
            attempt = loginAttemptRepository.save(new LoginAttempt(key, now));
        }
        attempt.refresh(now);
        return attempt;
    }

    private boolean isBlocked(LoginAttempt attempt) {
        return attempt == null || attempt.isBlocked(clock.instant());
    }

    private boolean isFull() {
        return loginAttemptRepository.countBuckets() >= MAX_BUCKETS;
    }

    /** 가득 찼다고 새 IP를 모두 막지 않도록 실패가 적고 오래된 기록부터 지운다. 진행 중인 차단은 지우지 않는다. */
    private boolean makeRoom(String keyInUse) {
        if (deleteExpiredLocked() == 0) {
            delete(loginAttemptRepository.findEvictableKeys(keyInUse, clock.instant(), CLEANUP_BATCH));
        }
        return !isFull();
    }

    private int deleteExpiredLocked() {
        Instant now = clock.instant();
        return delete(loginAttemptRepository.findExpiredKeys(now.minusSeconds(1800), now, CLEANUP_BATCH));
    }

    private int delete(List<String> keys) {
        return keys.isEmpty() ? 0 : loginAttemptRepository.deleteByKeys(keys);
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
