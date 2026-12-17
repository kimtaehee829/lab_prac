package kr.ac.syu.hnv.global.common;

import kr.ac.syu.hnv.global.exception.CustomException;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** API의 문자열 ID로 삭제되지 않은 콘텐츠를 찾는다. */
@Component
@RequiredArgsConstructor
public class ContentFinder {

    private final EntityManager entityManager;
    private final EntityLocker entityLocker;

    public <T extends BaseEntity> T find(Class<T> type, String rawId) {
        return requireLive(entityManager.find(type, parseId(rawId)));
    }

    public <T extends BaseEntity> T findForUpdate(Class<T> type, String rawId) {
        return requireLive(entityLocker.lock(type, parseId(rawId)));
    }

    /** 다른 콘텐츠에 연결할 대상을 잠그고 반환한다. null은 연결 없음을 뜻한다. */
    public <T extends BaseEntity> T reference(Class<T> type, String rawId) {
        if (rawId == null) {
            return null;
        }
        T value = entityLocker.lock(type, parseId(rawId));
        if (value == null || !value.isLive()) {
            throw CustomException.invalid("A linked item does not exist or has been deleted.");
        }
        return value;
    }

    /** 요청한 순서대로 반환하되, 교착을 줄이기 위해 잠금은 항상 ID 순서로 건다. */
    public <T extends BaseEntity> List<T> references(Class<T> type, List<String> rawIds) {
        if (rawIds == null) {
            return List.of();
        }
        if (new HashSet<>(rawIds).size() != rawIds.size()) {
            throw CustomException.invalid("Duplicate linked IDs are not allowed.");
        }
        Map<String, T> found = new HashMap<>();
        rawIds.stream()
                .sorted(Comparator.comparingLong(ContentFinder::parseId))
                .forEach(rawId -> found.put(rawId, reference(type, rawId)));
        return rawIds.stream().map(found::get).toList();
    }

    private static <T extends BaseEntity> T requireLive(T value) {
        if (value == null || !value.isLive()) {
            throw CustomException.notFound();
        }
        return value;
    }

    private static long parseId(String rawId) {
        if (rawId == null || !rawId.matches("[1-9][0-9]{0,18}")) {
            throw CustomException.invalid("Invalid ID.");
        }
        try {
            return Long.parseLong(rawId);
        } catch (NumberFormatException e) {
            throw CustomException.invalid("Invalid ID.");
        }
    }
}
