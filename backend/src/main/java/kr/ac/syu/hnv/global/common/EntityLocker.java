package kr.ac.syu.hnv.global.common;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * 행 잠금 전용 접근.
 *
 * <p>@Lock 쿼리 대신 EntityManager를 쓴다. 이미 조회한 엔티티를 쿼리로 다시 잠그면 오래된 상태가 그대로 남지만,
 * EntityManager는 잠그면서 version을 확인한다. @Repository여야 DB 교착 예외가 503 재시도 응답으로 변환된다.
 */
@Repository
@RequiredArgsConstructor
public class EntityLocker {

    private final EntityManager entityManager;

    /** 행을 잠그고 반환한다. 없으면 null. */
    public <T> T lock(Class<T> type, Object id) {
        return entityManager.find(type, id, LockModeType.PESSIMISTIC_WRITE);
    }

    public void lockManaged(Object entity) {
        entityManager.lock(entity, LockModeType.PESSIMISTIC_WRITE);
    }
}
