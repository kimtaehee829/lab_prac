package kr.ac.syu.hnv;

import java.time.*;
import java.util.List;
import jakarta.persistence.LockModeType;
import kr.ac.syu.hnv.Model.StorageTask;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.*;

@Service
public class StorageJobs {
    final Store db; final Clock clock; final Storage storage;
    StorageJobs(Store db,Clock clock,Storage storage) { this.db=db; this.clock=clock; this.storage=storage; }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public long prepareUpload(String key) {
        StorageTask t=new StorageTask(); t.storageKey=key; t.createdAt=clock.instant();
        // Record cleanup before external I/O. Successful DB insert cancels this job atomically.
        t.nextAttempt=clock.instant().plusSeconds(3600); db.save(t); db.flush(); return t.id;
    }
    @Scheduled(fixedDelayString="${hnv.storage.retry-delay-ms:10000}",initialDelay=10000)
    @Transactional
    public void retry() {
        List<StorageTask> tasks=db.em().createQuery("select t from StorageTask t where t.nextAttempt<=:now order by t.id",StorageTask.class)
            .setParameter("now",clock.instant()).setMaxResults(10).setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList();
        for(StorageTask t:tasks) {
            try { storage.delete(t.storageKey); db.em().remove(t); }
            catch(RuntimeException e) {
                t.attempts++; t.nextAttempt=clock.instant().plusSeconds(Math.min(86400,30L << Math.min(t.attempts,10)));
                // Persist retry state without logging endpoint, keys or credentials.
            }
        }
    }
}
