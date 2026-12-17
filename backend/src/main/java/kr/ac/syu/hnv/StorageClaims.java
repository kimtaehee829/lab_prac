package kr.ac.syu.hnv;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import kr.ac.syu.hnv.Model.StorageTask;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** All database work here is short; no storage adapter calls occur in these transactions. */
@Service
@Transactional(propagation=Propagation.REQUIRES_NEW)
public class StorageClaims {
    public record Claim(long id,String storageKey,String token) {}
    final Store db;
    final Clock clock;
    StorageClaims(Store db,Clock clock) { this.db=db; this.clock=clock; }

    public Claim claimOne() {
        var now=clock.instant();
        var tasks=db.em().createQuery("select t from StorageTask t where t.nextAttempt<=:now order by t.nextAttempt,t.id",StorageTask.class)
            .setParameter("now",now).setMaxResults(1).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
        if(tasks.isEmpty()) return null;
        StorageTask task=tasks.getFirst();
        if(task.nextAttempt.isAfter(now)) return null;
        // Monotonic fence: upload completion must never publish a file after cleanup starts.
        if(task.cleanupStartedAt==null) task.cleanupStartedAt=now;
        task.claimToken=UUID.randomUUID().toString(); task.claimUntil=now.plusSeconds(300);
        task.nextAttempt=task.claimUntil; db.flush();
        return new Claim(task.id,task.storageKey,task.claimToken);
    }

    public void complete(Claim claim,boolean deleted) {
        StorageTask task=db.lock(StorageTask.class,claim.id());
        if(task==null||!Objects.equals(task.claimToken,claim.token())) return;
        if(deleted) db.em().remove(task);
        else {
            task.attempts++;
            task.nextAttempt=clock.instant().plusSeconds(Math.min(86400,30L << Math.min(task.attempts,10)));
            task.claimToken=null; task.claimUntil=null;
        }
        db.flush();
    }
}
