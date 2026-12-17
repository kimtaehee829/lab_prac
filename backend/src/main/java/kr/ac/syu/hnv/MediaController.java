package kr.ac.syu.hnv;

import java.net.URI;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/media")
public class MediaController {
    final MediaService media; final ImageProcessor images; final Storage storage; final StorageJobs jobs; final AuthService auth;
    MediaController(MediaService media,ImageProcessor images,Storage storage,StorageJobs jobs,AuthService auth) {
        this.media=media; this.images=images; this.storage=storage; this.jobs=jobs; this.auth=auth;
    }
    @GetMapping Object list(@RequestParam(required=false) String q,@RequestParam(required=false) Boolean inUse,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="12") int size) {
        return media.list(q,inUse,page,size);
    }
    @GetMapping("/{id}") Object detail(@PathVariable String id) { return media.detail(id); }
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<?> upload(@RequestParam MultipartFile file,@RequestParam(defaultValue="") @Size(max=300) String altText,
        @RequestParam(defaultValue="") @Size(max=500) String sourceCredit,Authentication authentication) {
        var image=images.process(file); String key=UUID.randomUUID()+"."+image.extension();
        long task=jobs.prepareUpload(key);
        storage.put(key,image.bytes(),image.contentType());
        var value=media.complete(task,key,storage.url(key),image.contentType(),image.width(),image.height(),image.bytes().length,altText,sourceCredit,
            auth.current((AuthService.Principal)authentication.getPrincipal()));
        return ResponseEntity.created(URI.create("/api/v1/admin/media/"+value.get("id"))).body(value);
    }
    @PutMapping("/{id}") Object update(@PathVariable String id,@RequestBody @Valid Requests.MediaInput input) { return media.update(id,input); }
    @DeleteMapping("/{id}") ResponseEntity<Void> delete(@PathVariable String id,@RequestParam long version) { media.delete(id,version); return ResponseEntity.noContent().build(); }
}
