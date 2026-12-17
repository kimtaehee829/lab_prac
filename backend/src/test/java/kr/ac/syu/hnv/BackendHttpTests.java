package kr.ac.syu.hnv;

import static org.assertj.core.api.Assertions.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class BackendHttpTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate sql;
    @Autowired AuthService auth;
    @Autowired ObjectMapper mapper;
    @Autowired StorageJobs jobs;
    @MockitoSpyBean Storage storage;
    @Autowired ImageProcessor imageProcessor;
    static final String PASSWORD="Tests-only-password9";

    @BeforeEach void reset() {
        for(String table:List.of("SPRING_SESSION_ATTRIBUTES","SPRING_SESSION","news_image","news_member","news_theme","theme_member","site_theme","site_news","member_keyword")) sql.update("DELETE FROM "+table);
        sql.update("UPDATE site_settings SET hero_image_id=NULL,version=0");
        for(String table:List.of("news","research_theme","member","media","admin_account","storage_task")) sql.update("DELETE FROM "+table);
        sql.update("DELETE FROM login_attempt WHERE bucket_key<>'mutex'");
        assertThat(auth.bootstrap()).isTrue();
    }
    class Browser {
        final CookieManager cookies=new CookieManager(null,CookiePolicy.ACCEPT_ALL);
        final HttpClient client=HttpClient.newBuilder().cookieHandler(cookies).build();
        String token;
        HttpResponse<String> send(String method,String path,Object body,boolean csrf) throws Exception {
            if(csrf) refreshCsrf();
            var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/v1"+path));
            if(csrf) request.header("X-CSRF-TOKEN",token);
            request.header("Content-Type","application/json");
            request.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
            return client.send(request.build(),HttpResponse.BodyHandlers.ofString());
        }
        JsonNode json(HttpResponse<String> r) { return mapper.readTree(r.body()); }
        void refreshCsrf() throws Exception {
            var r=send("GET","/auth/csrf",null,false); assertThat(r.statusCode()).isEqualTo(200); token=json(r).get("token").asString();
        }
        HttpResponse<String> login(String password) throws Exception { return send("POST","/auth/login",Map.of("loginId","admin","password",password),true); }
        Browser ready() throws Exception {
            assertThat(login("0000").statusCode()).isEqualTo(200);
            assertThat(send("PUT","/auth/password",Map.of("currentPassword","0000","newPassword",PASSWORD),true).statusCode()).isEqualTo(204);
            assertThat(login(PASSWORD).statusCode()).isEqualTo(200); return this;
        }
        JsonNode create(String path,Object body) throws Exception {
            var response=send("POST",path,body,true);
            assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(201);
            assertThat(response.headers().firstValue("Location")).isPresent(); return json(response);
        }
        HttpResponse<String> upload(byte[] bytes,String type) throws Exception {
            refreshCsrf(); String boundary="HnVBoundary";
            var buffer=new ByteArrayOutputStream();
            buffer.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"altText\"\r\n\r\nTest image\r\n--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"test.png\"\r\nContent-Type: "+type+"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            buffer.write(bytes); buffer.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));
            var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/v1/admin/media"))
                .header("X-CSRF-TOKEN",token).header("Content-Type","multipart/form-data; boundary="+boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(buffer.toByteArray())).build();
            return client.send(request,HttpResponse.BodyHandlers.ofString());
        }
    }
    Map<String,Object> member(boolean visible) {
        return ContentService.map("nameKo","예시 연구원","nameEn","Example Researcher","role","MS","membershipStatus","CURRENT","bio","Example biography.",
            "researchKeywords",List.of("vision"),"photoId",null,"email","private@example.org","showEmail",false,
            "websiteUrl","https://example.org","linkedinUrl","https://www.linkedin.com/in/example","googleScholarUrl","https://scholar.google.com/citations?user=example",
            "sortOrder",0,"isVisible",visible);
    }
    Map<String,Object> news(String month) {
        return ContentService.map("title","Example news","summary","Example summary.","issueMonth",month,"category","RESEARCH","bodyMarkdown","Example body.",
            "coverImageId",null,"bodyImageIds",List.of(),"memberIds",List.of(),"themeIds",List.of());
    }
    Map<String,Object> theme(boolean visible) {
        return ContentService.map("title","Example research","summary","Example summary.","descriptionMarkdown","Example research description.","imageId",null,
            "memberIds",List.of(),"sortOrder",0,"isVisible",visible);
    }
    String id(JsonNode node) { assertThat(node.get("id").isString()).isTrue(); return node.get("id").asString(); }
    Map<String,Object> version(Map<String,Object> input,JsonNode saved) { input.put("version",saved.get("version").asLong()); return input; }
    JsonNode publish(Browser b,JsonNode saved) throws Exception {
        var response=b.send("PATCH","/admin/news/"+id(saved)+"/status",Map.of("status","PUBLISHED","version",saved.get("version").asLong()),true);
        assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(200); return b.json(response);
    }
    @Test void unauthorizedAndCsrfAreJsonAndNoStore() throws Exception {
        Browser b=new Browser();
        for(String method:List.of("GET","POST","PUT","DELETE")) {
            var r=b.send(method,"/admin/news",news("2026-01"),false);
            assertThat(r.statusCode()).isEqualTo(401); assertThat(b.json(r).get("code").asString()).isEqualTo("UNAUTHENTICATED");
            assertThat(r.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        }
        assertThat(b.send("POST","/admin/news",news("2026-01"),true).statusCode()).isEqualTo(401);
        var r=b.send("POST","/auth/login",Map.of("loginId","admin","password","0000"),false);
        assertThat(r.statusCode()).isEqualTo(403); assertThat(b.json(r).get("code").asString()).isEqualTo("CSRF_INVALID");
        b.ready(); r=b.send("POST","/admin/news",news("2026-01"),false);
        assertThat(r.statusCode()).isEqualTo(403); assertThat(b.json(r).get("code").asString()).isEqualTo("CSRF_INVALID");
    }
    @Test void initialPasswordGuardAndAllOldSessionsInvalidation() throws Exception {
        Browser one=new Browser(),two=new Browser();
        one.refreshCsrf(); String oldToken=one.token; String oldCookie=one.cookies.getCookieStore().getCookies().getFirst().getValue();
        var login=one.login("0000"); assertThat(login.statusCode()).isEqualTo(200); assertThat(one.json(login).get("requiresPasswordChange").asBoolean()).isTrue();
        assertThat(one.cookies.getCookieStore().getCookies().getFirst().getValue()).isNotEqualTo(oldCookie);
        one.refreshCsrf(); assertThat(one.token).isNotEqualTo(oldToken);
        assertThat(two.login("0000").statusCode()).isEqualTo(200);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM SPRING_SESSION WHERE PRINCIPAL_NAME IS NOT NULL",Long.class)).isGreaterThanOrEqualTo(2L);
        assertThat(one.send("GET","/auth/me",null,false).statusCode()).isEqualTo(200);
        for(String method:List.of("GET","POST")) {
            var blocked=one.send(method,"/admin/news",news("2026-01"),true);
            assertThat(blocked.statusCode()).isEqualTo(403); assertThat(one.json(blocked).get("code").asString()).isEqualTo("PASSWORD_CHANGE_REQUIRED");
        }
        var changed=one.send("PUT","/auth/password",Map.of("currentPassword","0000","newPassword",PASSWORD),true);
        assertThat(changed.statusCode()).isEqualTo(204); assertThat(changed.headers().allValues("Set-Cookie")).anyMatch(c->c.contains("Max-Age=0"));
        assertThat(two.send("GET","/admin/news",null,false).statusCode()).isEqualTo(401);
        assertThat(one.send("GET","/auth/me",null,false).statusCode()).isEqualTo(401);
        assertThat(one.login("0000").statusCode()).isEqualTo(401);
        assertThat(one.login(PASSWORD).statusCode()).isEqualTo(200);
        assertThat(one.json(one.send("GET","/auth/me",null,false)).get("requiresPasswordChange").asBoolean()).isFalse();
        assertThat(one.send("GET","/admin/dashboard",null,false).statusCode()).isEqualTo(200);
        assertThat(auth.bootstrap()).isFalse(); assertThat(new Browser().login(PASSWORD).statusCode()).isEqualTo(200);
    }
    @Test void passwordPolicyAndGenericFailuresAndDatabaseRateLimit() throws Exception {
        Browser b=new Browser(); assertThat(b.login("0000").statusCode()).isEqualTo(200);
        for(String password:List.of("","short","0000","x".repeat(65),"한".repeat(25))) {
            var response=b.send("PUT","/auth/password",Map.of("currentPassword","0000","newPassword",password),true);
            assertThat(response.statusCode()).isEqualTo(400); assertThat(b.json(response).get("code").asString()).isEqualTo("PASSWORD_POLICY_VIOLATION");
        }
        var wrong=b.send("PUT","/auth/password",Map.of("currentPassword","wrong","newPassword",PASSWORD),true);
        assertThat(wrong.statusCode()).isEqualTo(400); assertThat(b.json(wrong).get("code").asString()).isEqualTo("CURRENT_PASSWORD_INVALID");
        Browser bad=new Browser();
        for(int i=0;i<4;i++) assertThat(bad.login("wrong").statusCode()).isEqualTo(401);
        var limited=new Browser().login("0000"); assertThat(limited.statusCode()).isEqualTo(429); assertThat(limited.headers().firstValue("Retry-After")).contains("900");
        sql.update("DELETE FROM login_attempt WHERE bucket_key<>'mutex'");
        var missing=bad.send("POST","/auth/login",Map.of("loginId","unknown","password","wrong"),true);
        var existing=bad.login("wrong"); assertThat(missing.body()).isEqualTo(existing.body());
    }
    @Test void memberCrudValidationLinksAndPrivateFields() throws Exception {
        Browser b=new Browser().ready(); var input=member(false); JsonNode saved=b.create("/admin/members",input); String id=id(saved);
        assertThat(b.send("GET","/public/members/"+id,null,false).statusCode()).isEqualTo(404);
        input.put("isVisible",true); input.put("nameEn",""); version(input,saved);
        assertThat(b.send("PUT","/admin/members/"+id,input,true).statusCode()).isEqualTo(400);
        input.put("nameEn","Example Researcher"); var updated=b.send("PUT","/admin/members/"+id,input,true); assertThat(updated.statusCode()).isEqualTo(200);
        saved=b.json(updated); assertThat(saved.get("websiteUrl").asString()).isEqualTo("https://example.org");
        var publicMember=b.json(b.send("GET","/public/members/"+id,null,false));
        assertThat(publicMember.has("email")).isFalse(); assertThat(publicMember.has("websiteUrl")).isFalse();
        assertThat(publicMember.get("links").get("linkedinUrl").asString()).contains("linkedin.com");
        assertThat(publicMember.get("researchKeywords").get(0).asString()).isEqualTo("vision");
        for(String role:List.of("INTERN","STAFF")) { var invalid=member(false); invalid.put("role",role); assertThat(b.send("POST","/admin/members",invalid,true).statusCode()).isEqualTo(400); }
        var unknown=member(false); unknown.put("teamId","1"); var response=b.send("POST","/admin/members",unknown,true);
        assertThat(response.statusCode()).isEqualTo(400); assertThat(b.json(response).get("code").asString()).isEqualTo("UNKNOWN_FIELD");
        for(String url:List.of("http://example.org","javascript:alert(1)","https://linkedin.com.evil.test/profile","https://evil.test")) {
            var invalid=member(false); invalid.put("linkedinUrl",url); assertThat(b.send("POST","/admin/members",invalid,true).statusCode()).isEqualTo(400);
        }
        input.put("showEmail",true); version(input,saved); updated=b.send("PUT","/admin/members/"+id,input,true); saved=b.json(updated);
        assertThat(b.json(b.send("GET","/public/members/"+id,null,false)).get("email").asString()).isEqualTo("private@example.org");
        assertThat(b.send("DELETE","/admin/members/"+id+"?version="+saved.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        assertThat(b.send("GET","/admin/members/"+id,null,false).statusCode()).isEqualTo(404);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM member WHERE deleted_at IS NOT NULL",Long.class)).isEqualTo(1L);
    }
    @Test void newsDraftHiddenDeletedAndPublishedPutGuards() throws Exception {
        Browser b=new Browser().ready(); var input=news("2026-01"); JsonNode saved=b.create("/admin/news",input); String id=id(saved);
        assertThat(saved.get("status").asString()).isEqualTo("DRAFT"); assertThat(b.send("GET","/public/news/"+id,null,false).statusCode()).isEqualTo(404);
        input.put("status","PUBLISHED"); assertThat(b.send("POST","/admin/news",input,true).statusCode()).isEqualTo(400); input.remove("status");
        saved=publish(b,saved); String published=saved.get("publishedAt").asString();
        input.put("summary",""); version(input,saved); assertThat(b.send("PUT","/admin/news/"+id,input,true).statusCode()).isEqualTo(400);
        assertThat(b.json(b.send("GET","/public/news/"+id,null,false)).get("summary").asString()).isEqualTo("Example summary.");
        var invalid=b.send("PATCH","/admin/news/"+id+"/status",Map.of("status","DRAFT","version",saved.get("version").asLong()),true); assertThat(invalid.statusCode()).isEqualTo(400);
        var hidden=b.send("PATCH","/admin/news/"+id+"/status",Map.of("status","HIDDEN","version",saved.get("version").asLong()),true); saved=b.json(hidden);
        assertThat(b.send("GET","/public/news/"+id,null,false).statusCode()).isEqualTo(404);
        assertThat(b.json(b.send("GET","/admin/news/"+id,null,false)).get("status").asString()).isEqualTo("HIDDEN");
        assertThat(b.json(b.send("GET","/admin/news?status=HIDDEN",null,false)).get("totalElements").asInt()).isEqualTo(1);
        saved=publish(b,saved); assertThat(saved.get("publishedAt").asString()).isEqualTo(published);
        assertThat(b.send("DELETE","/admin/news/"+id+"?version="+saved.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        assertThat(b.send("GET","/admin/news/"+id,null,false).statusCode()).isEqualTo(404);
        assertThat(b.json(b.send("GET","/admin/news",null,false)).get("items").size()).isZero();
    }
    @Test void relationshipsAreFilteredAndRelationshipOnlyVersionChanges() throws Exception {
        Browser b=new Browser().ready(); JsonNode hidden=b.create("/admin/members",member(false)),visible=b.create("/admin/members",member(true));
        var themeInput=theme(true); themeInput.put("memberIds",List.of(id(hidden),id(visible))); JsonNode t=b.create("/admin/themes",themeInput);
        var input=news("2026-01"); input.put("memberIds",List.of(id(hidden),id(visible))); input.put("themeIds",List.of(id(t))); JsonNode n=publish(b,b.create("/admin/news",input));
        var detail=b.json(b.send("GET","/public/news/"+id(n),null,false)); assertThat(detail.get("members").size()).isEqualTo(1);
        assertThat(detail.get("members").get(0).get("researchKeywords").isArray()).isTrue();
        assertThat(b.json(b.send("GET","/admin/news/"+id(n),null,false)).get("memberIds").size()).isEqualTo(2);
        long old=t.get("version").asLong(); themeInput.put("memberIds",List.of(id(visible))); version(themeInput,t);
        var update=b.send("PUT","/admin/themes/"+id(t),themeInput,true); assertThat(update.statusCode()).isEqualTo(200); t=b.json(update); assertThat(t.get("version").asLong()).isGreaterThan(old);
        var conflict=b.send("PUT","/admin/themes/"+id(t),themeInput,true); assertThat(conflict.statusCode()).isEqualTo(409); assertThat(b.json(conflict).get("code").asString()).isEqualTo("VERSION_CONFLICT");
        assertThat(b.send("DELETE","/admin/members/"+id(visible)+"?version="+visible.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        assertThat(b.json(b.send("GET","/admin/news/"+id(n),null,false)).get("memberIds").size()).isEqualTo(1);
        input.put("memberIds",List.of(id(visible))); version(input,n);
        assertThat(b.send("PUT","/admin/news/"+id(n),input,true).statusCode()).isEqualTo(400);
        assertThat(b.json(b.send("GET","/admin/news/"+id(n),null,false)).get("memberIds").size()).isEqualTo(1);
    }
    @Test void latestMonthArchiveDashboardAndSiteSettings() throws Exception {
        Browser b=new Browser().ready(); JsonNode newest=publish(b,b.create("/admin/news",news("2026-02"))); publish(b,b.create("/admin/news",news("2026-01")));
        var home=b.json(b.send("GET","/public/home",null,false)); assertThat(home.get("latestNewsMonth").asString()).isEqualTo("2026-02");
        assertThat(home.has("members")).isFalse(); assertThat(home.get("site").has("contactEmail")).isFalse();
        var archive=b.json(b.send("GET","/public/news/archive",null,false)); assertThat(archive.isArray()).isTrue(); assertThat(archive.get(0).get("month").asString()).isEqualTo("2026-02");
        assertThat(b.send("GET","/public/news?month=2026-01&year=2026",null,false).statusCode()).isEqualTo(400);
        assertThat(b.send("GET","/public/news?size=51",null,false).statusCode()).isEqualTo(400);
        var future=news("9999-01"); assertThat(b.send("POST","/admin/news",future,true).statusCode()).isEqualTo(400);
        var site=ContentService.map("labName","Example HnV Lab","affiliation","Example university","headline","Example headline","introduction","Example introduction.","heroImageId",null,"heroImageAlt","","featuredThemeIds",List.of(),"featuredNewsIds",List.of(id(newest)),"version",0);
        var saved=b.send("PUT","/admin/site-settings",site,true); assertThat(saved.statusCode()).isEqualTo(200); assertThat(b.json(saved).get("version").asLong()).isGreaterThan(0);
        assertThat(b.json(b.send("GET","/public/home",null,false)).get("site").get("headline").asString()).isEqualTo("Example headline");
        assertThat(b.send("PUT","/admin/site-settings",site,true).statusCode()).isEqualTo(409);
        site.put("version",b.json(saved).get("version").asLong()); site.put("address","secret"); var unknown=b.send("PUT","/admin/site-settings",site,true);
        assertThat(unknown.statusCode()).isEqualTo(400); assertThat(b.json(unknown).get("code").asString()).isEqualTo("UNKNOWN_FIELD");
        var dashboard=b.json(b.send("GET","/admin/dashboard",null,false)); assertThat(dashboard.get("newsCount").asInt()).isEqualTo(2);
        assertThat(dashboard.get("recentChanges").size()).isEqualTo(2);
    }
    byte[] png() throws Exception { var out=new ByteArrayOutputStream(); ImageIO.write(new BufferedImage(3,2,BufferedImage.TYPE_INT_RGB),"png",out); return out.toByteArray(); }
    @Test void imageUploadValidationStaticReadInUseAndDeletionOutbox() throws Exception {
        Browser b=new Browser().ready(); var upload=b.upload(png(),"image/png"); assertThat(upload.statusCode()).withFailMessage(upload.body()).isEqualTo(201);
        JsonNode image=b.json(upload); String id=id(image); assertThat(image.get("width").asInt()).isEqualTo(3);
        String key=sql.queryForObject("SELECT storage_key FROM media WHERE id=?",String.class,Long.valueOf(id));
        var local=b.client.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/media/"+key)).GET().build(),HttpResponse.BodyHandlers.ofByteArray());
        assertThat(local.statusCode()).isEqualTo(200); assertThat(ImageIO.read(new java.io.ByteArrayInputStream(local.body()))).isNotNull();
        assertThat(b.upload(png(),"image/jpeg").statusCode()).isEqualTo(415);
        assertThat(b.upload("<svg/>".getBytes(StandardCharsets.UTF_8),"image/png").statusCode()).isEqualTo(415);
        var input=news("2026-01"); input.put("bodyImageIds",List.of(id)); JsonNode n=b.create("/admin/news",input);
        assertThat(b.json(b.send("GET","/admin/media/"+id,null,false)).get("inUse").asBoolean()).isTrue();
        var used=b.send("DELETE","/admin/media/"+id+"?version=0",null,true); assertThat(used.statusCode()).isEqualTo(409); assertThat(b.json(used).get("code").asString()).isEqualTo("MEDIA_IN_USE");
        input.put("bodyImageIds",List.of()); version(input,n); assertThat(b.send("PUT","/admin/news/"+id(n),input,true).statusCode()).isEqualTo(200);
        assertThat(b.send("DELETE","/admin/media/"+id+"?version=0",null,true).statusCode()).isEqualTo(204);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM storage_task",Long.class)).isEqualTo(1);
        jobs.retry(); assertThat(sql.queryForObject("SELECT COUNT(*) FROM storage_task",Long.class)).isZero();
        assertThat(b.send("GET","/admin/media/"+id,null,false).statusCode()).isEqualTo(404);
        assertThat(b.client.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/media/"+key)).GET().build(),HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(404);
    }
    @Test void webpEncoderDecoderRoundTripIsAvailable() throws Exception {
        var image=new BufferedImage(4,3,BufferedImage.TYPE_INT_RGB); var bytes=new ByteArrayOutputStream();
        assertThat(ImageIO.write(image,"webp",bytes)).isTrue();
        var cleaned=imageProcessor.process(new org.springframework.mock.web.MockMultipartFile("file","test.webp","image/webp",bytes.toByteArray()));
        assertThat(cleaned.contentType()).isEqualTo("image/webp"); assertThat(ImageIO.read(new java.io.ByteArrayInputStream(cleaned.bytes())).getWidth()).isEqualTo(4);
    }
    @Test void logoutInvalidatesPersistedSession() throws Exception {
        Browser b=new Browser().ready(); b.refreshCsrf(); var cookies=new ArrayList<>(b.cookies.getCookieStore().getCookies());
        assertThat(b.send("POST","/auth/logout",null,true).statusCode()).isEqualTo(204);
        b.cookies.getCookieStore().removeAll(); for(HttpCookie c:cookies) b.cookies.getCookieStore().add(URI.create("http://localhost:"+port),c);
        assertThat(b.send("GET","/auth/me",null,false).statusCode()).isEqualTo(401);
    }
    @Test void concurrentScalarEditsHaveExactlyOneWinner() throws Exception {
        Browser one=new Browser().ready(),two=new Browser(); assertThat(two.login(PASSWORD).statusCode()).isEqualTo(200);
        JsonNode saved=one.create("/admin/news",news("2026-01")); String path="/admin/news/"+id(saved);
        var a=version(news("2026-01"),saved); a.put("title","Example revision A");
        var b=version(news("2026-01"),saved); b.put("title","Example revision B");
        var start=new java.util.concurrent.CountDownLatch(1);
        try(var pool=java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var first=pool.submit(()->{start.await(); return one.send("PUT",path,a,true).statusCode();});
            var second=pool.submit(()->{start.await(); return two.send("PUT",path,b,true).statusCode();});
            start.countDown(); assertThat(List.of(first.get(),second.get())).containsExactlyInAnyOrder(200,409);
        }
    }
    @Test void hiddenReferencesStillProtectMediaAcrossAllContentTypes() throws Exception {
        Browser b=new Browser().ready(); var uploaded=b.upload(png(),"image/png"); assertThat(uploaded.statusCode()).isEqualTo(201);
        String image=id(b.json(uploaded));
        var person=member(false); person.put("photoId",image); JsonNode p=b.create("/admin/members",person);
        var theme=theme(false); theme.put("imageId",image); JsonNode t=b.create("/admin/themes",theme);
        var uses=b.json(b.send("GET","/admin/media/"+image,null,false)); assertThat(uses.get("usages").size()).isEqualTo(2);
        assertThat(b.send("DELETE","/admin/media/"+image+"?version=0",null,true).statusCode()).isEqualTo(409);
        assertThat(b.send("DELETE","/admin/members/"+id(p)+"?version="+p.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        assertThat(b.send("DELETE","/admin/themes/"+id(t)+"?version="+t.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        var site=b.json(b.send("GET","/admin/site-settings",null,false));
        var input=ContentService.map("labName",site.get("labName").asString(),"affiliation",site.get("affiliation").asString(),"headline",site.get("headline").asString(),
            "introduction",site.get("introduction").asString(),"heroImageId",image,"heroImageAlt","","featuredThemeIds",List.of(),"featuredNewsIds",List.of(),"version",site.get("version").asLong());
        assertThat(b.send("PUT","/admin/site-settings",input,true).statusCode()).isEqualTo(200);
        assertThat(b.send("DELETE","/admin/media/"+image+"?version=0",null,true).statusCode()).isEqualTo(409);
        uses=b.json(b.send("GET","/admin/media/"+image,null,false)); assertThat(uses.get("usages").get(0).get("type").asString()).isEqualTo("site-settings");
    }
    @Test void relationshipReorderingPersistsAndDuplicateIdsRollback() throws Exception {
        Browser b=new Browser().ready(); JsonNode first=b.create("/admin/members",member(true)),second=b.create("/admin/members",member(true));
        var input=theme(true); input.put("memberIds",List.of(id(first),id(second))); JsonNode saved=b.create("/admin/themes",input);
        input.put("memberIds",List.of(id(second),id(first))); version(input,saved);
        var updated=b.send("PUT","/admin/themes/"+id(saved),input,true); assertThat(updated.statusCode()).withFailMessage(updated.body()).isEqualTo(200); saved=b.json(updated);
        assertThat(saved.get("memberIds").get(0).asString()).isEqualTo(id(second));
        input.put("memberIds",List.of(id(first),id(first))); version(input,saved); assertThat(b.send("PUT","/admin/themes/"+id(saved),input,true).statusCode()).isEqualTo(400);
        assertThat(b.json(b.send("GET","/admin/themes/"+id(saved),null,false)).get("memberIds").get(0).asString()).isEqualTo(id(second));
    }
    @Test void organizationAlumniAndThemeVisibilityUsePublicFilters() throws Exception {
        Browser b=new Browser().ready(); var professor=member(true); professor.put("role","PROFESSOR"); b.create("/admin/members",professor);
        var alumnus=member(true); alumnus.put("membershipStatus","ALUMNI"); b.create("/admin/members",alumnus); b.create("/admin/members",member(false));
        var organization=b.json(b.send("GET","/public/organization",null,false));
        assertThat(organization.get("groups").size()).isEqualTo(6); assertThat(organization.get("groups").get(0).get("role").asString()).isEqualTo("PROFESSOR");
        assertThat(organization.get("groups").get(0).get("members").size()).isEqualTo(1);
        assertThat(b.json(b.send("GET","/public/members",null,false)).get("totalElements").asInt()).isEqualTo(1);
        assertThat(b.json(b.send("GET","/public/members?membershipStatus=ALUMNI",null,false)).get("totalElements").asInt()).isEqualTo(1);
        JsonNode hidden=b.create("/admin/themes",theme(false));
        assertThat(b.send("GET","/public/themes/"+id(hidden),null,false).statusCode()).isEqualTo(404);
        assertThat(b.json(b.send("GET","/admin/themes/"+id(hidden),null,false)).get("isVisible").asBoolean()).isFalse();
        assertThat(b.send("DELETE","/admin/themes/"+id(hidden)+"?version="+hidden.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        assertThat(b.send("GET","/admin/themes/"+id(hidden),null,false).statusCode()).isEqualTo(404);
    }
    @Test void durableOrphanCleanupRetriesAnActualStorageFailure() throws Exception {
        String key=UUID.randomUUID()+".png"; long task=jobs.prepareUpload(key); storage.put(key,png(),"image/png");
        sql.update("UPDATE storage_task SET next_attempt=? WHERE id=?",java.sql.Timestamp.from(Instant.now().minusSeconds(1)),task);
        org.mockito.Mockito.doThrow(new ApiProblem(503,"STORAGE_UNAVAILABLE","Simulated storage outage")).doCallRealMethod().when(storage).delete(key);
        jobs.retry();
        assertThat(sql.queryForObject("SELECT attempts FROM storage_task WHERE id=?",Integer.class,task)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT next_attempt FROM storage_task WHERE id=?",java.sql.Timestamp.class,task).toInstant()).isAfter(Instant.now());
        sql.update("UPDATE storage_task SET next_attempt=? WHERE id=?",java.sql.Timestamp.from(Instant.now().minusSeconds(1)),task);
        jobs.retry(); assertThat(sql.queryForObject("SELECT COUNT(*) FROM storage_task WHERE id=?",Long.class,task)).isZero();
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM media",Long.class)).isZero();
    }
}
