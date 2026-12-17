package kr.ac.syu.hnv;

import java.time.*;
import kr.ac.syu.hnv.Model.StorageTask;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.*;

@Service
public class StorageJobs {
    final Store db; final Clock clock; final Storage storage; final StorageClaims claims;
    StorageJobs(Store db,Clock clock,Storage storage,StorageClaims claims) { this.db=db; this.clock=clock; this.storage=storage; this.claims=claims; }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public long prepareUpload(String key) {
        StorageTask t=new StorageTask(); t.storageKey=key; t.createdAt=clock.instant();
        // Record cleanup before external I/O. Successful DB insert cancels this job atomically.
        t.nextAttempt=clock.instant().plusSeconds(3600); db.save(t); db.flush(); return t.id;
    }
    @Scheduled(fixedDelayString="${hnv.storage.retry-delay-ms:10000}",initialDelayString="${hnv.storage.initial-delay-ms:10000}")
    @Transactional(propagation=Propagation.NOT_SUPPORTED)
    public void retry() {
        for(int i=0;i<10;i++) {
            StorageClaims.Claim claim=claims.claimOne();
            if(claim==null) return;
            boolean deleted;
            try { storage.delete(claim.storageKey()); deleted=true; }
            catch(RuntimeException e) { deleted=false; }
            // A failed completion commit leaves a recoverable five-minute lease.
            claims.complete(claim,deleted);
        }
    }
}
