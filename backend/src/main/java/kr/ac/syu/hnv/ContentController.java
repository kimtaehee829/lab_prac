package kr.ac.syu.hnv;

import java.net.URI;
import java.util.Map;
import jakarta.validation.Valid;
import kr.ac.syu.hnv.Model.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
public class ContentController {
    final ContentService service; final AuthService auth;
    ContentController(ContentService service,AuthService auth) { this.service=service; this.auth=auth; }
    @GetMapping("/api/v1/public/home") Object home() { return service.home(); }
    @GetMapping("/api/v1/public/news/archive") Object archive() { return service.archive(); }
    @GetMapping("/api/v1/public/organization") Object organization() { return service.organization(); }
    @GetMapping("/api/v1/public/{kind:news|members|themes}")
    Object publicList(@PathVariable String kind,@RequestParam Map<String,String> filters,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="12") int size) {
        return service.list(kind,false,filters,page,size);
    }
    @GetMapping("/api/v1/public/{kind:news|members|themes}/{id}")
    Object publicDetail(@PathVariable String kind,@PathVariable String id) { return service.detail(kind,id,false); }
    @GetMapping("/api/v1/admin/dashboard") Object dashboard() { return service.dashboard(); }
    @GetMapping("/api/v1/admin/site-settings") Object site() { return service.site(true); }
    @PutMapping("/api/v1/admin/site-settings") Object site(@RequestBody @Valid Requests.SiteInput input) { return service.saveSite(input); }
    @GetMapping("/api/v1/admin/{kind:news|members|themes}")
    Object adminList(@PathVariable String kind,@RequestParam Map<String,String> filters,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="12") int size) {
        return service.list(kind,true,filters,page,size);
    }
    @GetMapping("/api/v1/admin/{kind:news|members|themes}/{id}")
    Object adminDetail(@PathVariable String kind,@PathVariable String id) { return service.detail(kind,id,true); }
    AdminAccount actor(Authentication authentication) {
        AdminAccount a=auth.current((AuthService.Principal)authentication.getPrincipal());
        if(a==null) throw new ApiProblem(401,"UNAUTHENTICATED","Authentication is required."); return a;
    }
    ResponseEntity<?> created(String kind,Map<String,Object> value) {
        return ResponseEntity.created(URI.create("/api/v1/admin/"+kind+"/"+value.get("id"))).body(value);
    }
    @PostMapping("/api/v1/admin/news") ResponseEntity<?> createNews(@RequestBody @Valid Requests.NewsInput input,Authentication a) { return created("news",service.saveNews(null,input,actor(a))); }
    @PutMapping("/api/v1/admin/news/{id}") Object editNews(@PathVariable String id,@RequestBody @Valid Requests.NewsInput input,Authentication a) { return service.saveNews(id,input,actor(a)); }
    @PatchMapping("/api/v1/admin/news/{id}/status") Object status(@PathVariable String id,@RequestBody @Valid Requests.StatusInput input,Authentication a) { return service.status(id,input,actor(a)); }
    @PostMapping("/api/v1/admin/members") ResponseEntity<?> createMember(@RequestBody @Valid Requests.MemberInput input) { return created("members",service.saveMember(null,input)); }
    @PutMapping("/api/v1/admin/members/{id}") Object editMember(@PathVariable String id,@RequestBody @Valid Requests.MemberInput input) { return service.saveMember(id,input); }
    @PostMapping("/api/v1/admin/themes") ResponseEntity<?> createTheme(@RequestBody @Valid Requests.ThemeInput input) { return created("themes",service.saveTheme(null,input)); }
    @PutMapping("/api/v1/admin/themes/{id}") Object editTheme(@PathVariable String id,@RequestBody @Valid Requests.ThemeInput input) { return service.saveTheme(id,input); }
    @DeleteMapping("/api/v1/admin/{kind:news|members|themes}/{id}")
    ResponseEntity<Void> delete(@PathVariable String kind,@PathVariable String id,@RequestParam long version) {
        service.delete(kind.equals("news")?News.class:kind.equals("members")?Member.class:Theme.class,id,version);
        return ResponseEntity.noContent().build();
    }
}
