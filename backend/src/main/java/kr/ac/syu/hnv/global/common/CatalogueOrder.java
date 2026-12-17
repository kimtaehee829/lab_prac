package kr.ac.syu.hnv.global.common;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.ObjIntConsumer;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

/** Called within the domain service transaction, before locking any content rows. */
@Repository
@RequiredArgsConstructor
public class CatalogueOrder {
    private final EntityLocker locker;
    private final EntityManager entityManager;
    private final Clock clock;

    public void lock(String catalogue) {
        locker.lock(ContentOrderLock.class, catalogue);
    }

    public <T extends BaseEntity> int lastPosition(Class<T> type, ToIntFunction<T> position) {
        return live(type).stream().mapToInt(position).max().orElse(-1) + 1;
    }

    public <T extends BaseEntity> OrderResponse reorder(String catalogue, Class<T> type, OrderRequest request,
                                                       ObjIntConsumer<T> assign) {
        return reorder(catalogue, type, request, assign, ordered -> { });
    }

    public <T extends BaseEntity> OrderResponse reorder(String catalogue, Class<T> type, OrderRequest request,
                                                       ObjIntConsumer<T> assign, Consumer<List<T>> validateOrder) {
        lock(catalogue);
        List<T> current = live(type);
        Map<String, T> byId = current.stream().collect(Collectors.toMap(e -> e.getId().toString(), e -> e));
        var seen = new HashSet<String>();
        if (request.items().size() != current.size()) throw conflict();
        for (var item : request.items()) {
            T entity = byId.get(item.id());
            if (!seen.add(item.id()) || entity == null || entity.getVersion() != item.version()) throw conflict();
        }
        validateOrder.accept(request.items().stream().map(item -> byId.get(item.id())).toList());
        for (int i = 0; i < request.items().size(); i++) {
            T entity = byId.get(request.items().get(i).id());
            assign.accept(entity, i);
            entity.touch(clock.instant());
        }
        entityManager.flush();
        return new OrderResponse(java.util.stream.IntStream.range(0, request.items().size()).mapToObj(i -> {
            T entity = byId.get(request.items().get(i).id());
            return new OrderResponse.Item(entity.getId().toString(), entity.getVersion(), i);
        }).toList());
    }

    private <T extends BaseEntity> List<T> live(Class<T> type) {
        // Stable row locking order also applies when requests ask for the reverse order.
        return entityManager.createQuery("select e from " + type.getSimpleName()
                + " e where e.deletedAt is null order by e.id", type)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
    }

    private static CustomException conflict() {
        return new CustomException(ErrorCode.VERSION_CONFLICT,
                "The catalogue changed or contains duplicate items. Reload all items (including hidden and alumni) before ordering.");
    }
}
