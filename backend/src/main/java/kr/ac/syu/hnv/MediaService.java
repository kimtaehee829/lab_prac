package kr.ac.syu.hnv;

import java.time.Clock;
import java.util.*;
import kr.ac.syu.hnv.Model.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MediaService {
    final Store db; final ContentService content; final Clock clock;
    MediaService(Store db,ContentService content,Clock clock) { this.db=db; this.content=content; this.clock=clock; }
    public Map<String,Object> complete(long taskId,String key,String url,String type,int width,int height,long size,String alt,String credit,AdminAccount actor) {
        StorageTask task=db.lock(StorageTask.class,taskId);
        if(task==null||task.cleanupStartedAt!=null||!task.storageKey.equals(key))
            throw new ApiProblem(503,"STORAGE_UNAVAILABLE","Upload cleanup has already begun. Upload again.");
        Media a=new Media(); a.storageKey=key; a.url=url; a.contentType=type; a.width=width; a.height=height; a.sizeBytes=size;
        a.altText=ContentService.text(alt); a.sourceCredit=credit; a.uploadedBy=actor; a.createdAt=clock.instant(); a.updatedAt=clock.instant();
        db.save(a); db.em().remove(task); db.flush(); return content.media(a,true);
    }
    public Object list(String q,Boolean inUse,int page,int size) {
        if(q!=null&&q.length()>100) throw ApiProblem.invalid("q must be at most 100 characters.");
        var items=db.all(Media.class,"Media").stream().filter(content::live).filter(m->content.search(m.altText,m.sourceCredit,q))
            .sorted(Comparator.comparing((Media m)->m.id).reversed()).map(m->content.media(m,true))
            .filter(m->inUse==null||inUse.equals(m.get("inUse"))).toList();
        return content.page(items,page,size);
    }
    public Object detail(String id) {
        Media a=content.content(Media.class,id,false); var dto=content.media(a,true); dto.put("usages",content.mediaUses(a)); return dto;
    }
    public Object update(String id,Requests.MediaInput input) {
        Media a=content.content(Media.class,id,true); ContentService.version(a.version,input.version());
        a.altText=ContentService.text(input.altText()); a.sourceCredit=input.sourceCredit(); content.touch(a); db.flush(); return content.media(a,true);
    }
    public void delete(String id,long version) {
        Media a=content.content(Media.class,id,true); ContentService.version(a.version,version);
        var uses=content.mediaUses(a);
        if(!uses.isEmpty()) throw new ApiProblem(409,"MEDIA_IN_USE","This image is used by content.",uses);
        a.deletedAt=clock.instant(); content.touch(a);
        StorageTask t=new StorageTask(); t.storageKey=a.storageKey; t.createdAt=clock.instant(); t.nextAttempt=clock.instant(); db.save(t); db.flush();
    }
}
