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
import kr.ac.syu.hnv.domain.admin.service.AdminAccountService;
import kr.ac.syu.hnv.domain.attachment.storage.AttachmentStorage;
import kr.ac.syu.hnv.domain.attachment.service.DocumentValidatorTests;
import kr.ac.syu.hnv.domain.auth.service.*;
import kr.ac.syu.hnv.domain.media.entity.Media;
import kr.ac.syu.hnv.domain.media.service.*;
import kr.ac.syu.hnv.domain.media.storage.ImageStorage;
import kr.ac.syu.hnv.domain.news.entity.News;
import kr.ac.syu.hnv.global.common.EntityLocker;
import kr.ac.syu.hnv.global.exception.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties="spring.datasource.url=jdbc:h2:mem:hnv;MODE=MySQL;DATABASE_TO_LOWER=TRUE;IGNORECASE=TRUE;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
class BackendHttpTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate sql;
    @Autowired AuthService auth;
    @Autowired AdminAccountService accounts;
    @Autowired LoginAttemptService attempts;
    @Autowired ObjectMapper mapper;
    @Autowired StorageCleanupService jobs;
    @Autowired StorageClaimService claims;
    @Autowired MediaService media;
    @MockitoSpyBean EntityLocker locker;
    @MockitoSpyBean ImageStorage storage;
    @MockitoSpyBean AttachmentStorage attachmentStorage;
    @Autowired ImageProcessor imageProcessor;
    static final String PASSWORD="Tests-only-password9";

    @BeforeEach void reset() {
        for(String table:List.of("SPRING_SESSION_ATTRIBUTES","SPRING_SESSION","news_attachment","theme_attachment","news_image","news_member","news_theme","theme_member","site_theme","site_news","member_keyword")) sql.update("DELETE FROM "+table);
        sql.update("UPDATE site_settings SET hero_image_id=NULL,version=0");
        for(String table:List.of("news","research_theme","member","media","attachment","admin_account","storage_task")) sql.update("DELETE FROM "+table);
        sql.update("DELETE FROM login_attempt WHERE bucket_key<>'mutex'");
        assertThat(accounts.bootstrap()).isTrue();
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
        HttpResponse<String> raw(String method,String path,String contentType,String body) throws Exception {
            refreshCsrf();
            var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/v1"+path))
                .header("X-CSRF-TOKEN",token).header("Content-Type",contentType)
                .method(method,HttpRequest.BodyPublishers.ofString(body)).build();
            return client.send(request,HttpResponse.BodyHandlers.ofString());
        }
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
            return upload(bytes, type, true);
        }
        HttpResponse<String> upload(byte[] bytes,String type,boolean includeAlt) throws Exception {
            refreshCsrf(); String boundary="HnVBoundary";
            var buffer=new ByteArrayOutputStream();
            if(includeAlt) buffer.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"altText\"\r\n\r\nTest image\r\n").getBytes(StandardCharsets.UTF_8));
            buffer.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\"test.png\"\r\nContent-Type: "+type+"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            buffer.write(bytes); buffer.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));
            var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/v1/admin/media"))
                .header("X-CSRF-TOKEN",token).header("Content-Type","multipart/form-data; boundary="+boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(buffer.toByteArray())).build();
            return client.send(request,HttpResponse.BodyHandlers.ofString());
        }
        HttpResponse<String> document(byte[] bytes,String name,boolean csrf) throws Exception {
            if(csrf) refreshCsrf(); String boundary="AttachmentBoundary"; var buffer=new ByteArrayOutputStream();
            buffer.write(("--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\""+name+"\"\r\nContent-Type: application/x-fake\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            buffer.write(bytes);buffer.write(("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8));
            var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/v1/admin/attachments"))
                    .header("Content-Type","multipart/form-data; boundary="+boundary);
            if(csrf) request.header("X-CSRF-TOKEN",token);
            return client.send(request.POST(HttpRequest.BodyPublishers.ofByteArray(buffer.toByteArray())).build(),HttpResponse.BodyHandlers.ofString());
        }
        HttpResponse<byte[]> download(String method,String path) throws Exception {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:"+port+path)).method(method,HttpRequest.BodyPublishers.noBody()).build(),HttpResponse.BodyHandlers.ofByteArray());
        }
    }
    static Map<String,Object> map(Object... pairs) {
        var m=new LinkedHashMap<String,Object>();
        for(int i=0;i<pairs.length;i+=2) m.put((String)pairs[i],pairs[i+1]);
        return m;
    }
    int loginStatus(String loginId,String password,String ip) {
        var result=auth.authenticate(loginId,password,ip);
        return result.isFailure()?result.error().getStatus():200;
    }
    Media uploaded(String key) {
        return Media.builder().storageKey(key).contentType("image/png").width(3).height(2).sizeBytes(10).now(Instant.now()).build();
    }
    Map<String,Object> member(boolean visible) {
        return map("nameKo","예시 연구원","nameEn","Example Researcher","role","MS","membershipStatus","CURRENT","bio","Example biography.",
            "researchKeywords",List.of("vision"),"photoId",null,"email","private@example.org","showEmail",false,
            "websiteUrl","https://example.org","linkedinUrl","https://www.linkedin.com/in/example","googleScholarUrl","https://scholar.google.com/citations?user=example",
            "sortOrder",0,"isVisible",visible);
    }
    Map<String,Object> news(String month) {
        return map("title","Example news","summary","Example summary.","issueMonth",month,"category","RESEARCH","bodyMarkdown","Example body.",
            "coverImageId",null,"bodyImageIds",List.of(),"memberIds",List.of(),"themeIds",List.of());
    }
    Map<String,Object> theme(boolean visible) {
        return map("title","Example research","summary","Example summary.","descriptionMarkdown","Example research description.","imageId",null,
            "memberIds",List.of(),"sortOrder",0,"isVisible",visible);
    }
    String id(JsonNode node) { assertThat(node.get("id").isString()).isTrue(); return node.get("id").asString(); }
    Map<String,Object> version(Map<String,Object> input,JsonNode saved) { input.put("version",saved.get("version").asLong()); return input; }
    JsonNode publish(Browser b,JsonNode saved) throws Exception {
        var response=b.send("PATCH","/admin/news/"+id(saved)+"/status",Map.of("status","PUBLISHED","version",saved.get("version").asLong()),true);
        assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(200); return b.json(response);
    }
    Map<String,Object> orderItem(JsonNode item) {
        return map("id",id(item),"version",item.get("version").asLong());
    }
    JsonNode detail(Browser b,String resource,JsonNode item) throws Exception {
        return b.json(b.send("GET","/admin/"+resource+"/"+id(item),null,false));
    }

    JsonNode document(Browser b,String name) throws Exception {
        var response=b.document(DocumentValidatorTests.pdf(),name,true);
        assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(201);return b.json(response);
    }
    String publicDocument(JsonNode document) {return "/api/v1/public/attachments/"+id(document)+"/download";}

    @Test void attachmentsRequireAuthenticationCsrfAndCompletedPasswordChange() throws Exception {
        Browser b=new Browser(); byte[] pdf=DocumentValidatorTests.pdf();
        assertThat(b.document(pdf,"report.pdf",false).statusCode()).isEqualTo(401);
        assertThat(b.download("GET","/api/v1/admin/attachments/1/download").statusCode()).isEqualTo(401);
        assertThat(b.download("HEAD","/api/v1/admin/attachments/1/download").statusCode()).isEqualTo(401);
        b.login("0000"); assertThat(b.document(pdf,"report.pdf",true).statusCode()).isEqualTo(403);
        assertThat(b.download("GET","/api/v1/admin/attachments/1/download").statusCode()).isEqualTo(403);
        b.send("PUT","/auth/password",map("currentPassword","0000","newPassword",PASSWORD),true);b.login(PASSWORD);
        assertThat(b.document(pdf,"report.pdf",false).statusCode()).isEqualTo(403);
        assertThat(b.document(pdf,"report.pdf",true).statusCode()).isEqualTo(201);
    }

    @Test void unicodeDocumentDownloadUsesProtectedNamespaceSafeDispositionAndHead() throws Exception {
        Browser b=new Browser().ready();JsonNode file=document(b,"연구 자료.pdf");
        String path="/api/v1/admin/attachments/"+id(file)+"/download";
        assertThat(file.get("downloadUrl").asString()).isEqualTo(path);
        assertThat(file.get("fileName").asString()).isEqualTo("연구 자료.pdf");
        assertThat(file.get("contentType").asString()).isEqualTo("application/pdf");
        var downloaded=b.download("GET",path); assertThat(downloaded.statusCode()).isEqualTo(200);
        assertThat(downloaded.body().length).isEqualTo(file.get("sizeBytes").asInt());
        assertThat(new String(downloaded.body(),0,5,StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        String disposition=downloaded.headers().firstValue("Content-Disposition").orElseThrow();
        assertThat(disposition).startsWith("attachment;").contains("filename*=UTF-8''").doesNotContain("\r","\n");
        assertThat(org.springframework.http.ContentDisposition.parse(disposition).getFilename()).isEqualTo("연구 자료.pdf");
        assertThat(downloaded.headers().firstValue("Content-Type")).contains("application/pdf");
        assertThat(downloaded.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        assertThat(downloaded.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
        var head=b.download("HEAD",path);assertThat(head.statusCode()).isEqualTo(200);assertThat(head.body()).isEmpty();
        assertThat(head.headers().firstValue("Content-Length")).contains(file.get("sizeBytes").asString());
        String key=sql.queryForObject("SELECT storage_key FROM attachment WHERE id=?",String.class,Long.parseLong(id(file)));
        assertThat(key).doesNotContain("연구","자료");
        assertThat(b.send("GET","/../media/"+key,null,false).statusCode()).isNotEqualTo(200);
        var anonymous=new Browser(); assertThat(anonymous.download("GET",publicDocument(file)).statusCode()).isEqualTo(404);
        assertThat(anonymous.download("HEAD",publicDocument(file)).statusCode()).isEqualTo(404);
    }

    @Test void attachmentDownloadsFollowAllLiveNewsAndThemeVisibilityReferences() throws Exception {
        Browser b=new Browser().ready(),anonymous=new Browser(); JsonNode file=document(b,"reference.pdf"); String publicPath=publicDocument(file);
        var input=news("2026-01");input.put("attachmentIds",List.of(id(file)));JsonNode saved=b.create("/admin/news",input);
        var absent=anonymous.download("GET","/api/v1/public/attachments/999999999/download");
        assertThat(anonymous.download("GET",publicPath).body()).isEqualTo(absent.body());
        saved=publish(b,saved);
        var publicDetail=b.json(b.send("GET","/public/news/"+id(saved),null,false));
        assertThat(publicDetail.get("attachments").get(0).get("downloadUrl").asString()).isEqualTo(publicPath);
        assertThat(anonymous.download("GET",publicPath).statusCode()).isEqualTo(200);
        assertThat(anonymous.download("HEAD",publicPath).statusCode()).isEqualTo(200);
        var t=theme(true);t.put("attachmentIds",List.of(id(file)));JsonNode theme=b.create("/admin/themes",t);
        assertThat(b.json(b.send("GET","/public/themes/"+id(theme),null,false)).get("attachments").get(0).get("downloadUrl").asString()).isEqualTo(publicPath);
        var hidden=b.send("PATCH","/admin/news/"+id(saved)+"/status",map("status","HIDDEN","version",saved.get("version").asLong()),true);assertThat(hidden.statusCode()).isEqualTo(200);saved=b.json(hidden);
        assertThat(anonymous.download("GET",publicPath).statusCode()).isEqualTo(200);
        t.put("isVisible",false);version(t,theme);var hideTheme=b.send("PUT","/admin/themes/"+id(theme),t,true);assertThat(hideTheme.statusCode()).isEqualTo(200);theme=b.json(hideTheme);
        assertThat(anonymous.download("GET",publicPath).body()).isEqualTo(absent.body());
        assertThat(anonymous.download("HEAD",publicPath).statusCode()).isEqualTo(404);
        assertThat(b.send("DELETE","/admin/themes/"+id(theme)+"?version="+theme.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        assertThat(b.send("DELETE","/admin/news/"+id(saved)+"?version="+saved.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        assertThat(anonymous.download("GET",publicPath).body()).isEqualTo(absent.body());
        assertThat(b.download("GET",file.get("downloadUrl").asString()).statusCode()).isEqualTo(200);
    }

    @Test void attachmentAssociationOmissionPreservesExplicitEmptyDetachesAndOrderingPersists() throws Exception {
        Browser b=new Browser().ready();JsonNode a=document(b,"first.pdf"),c=document(b,"second.pdf");
        for(String resource:List.of("news","themes")) {
            var input=resource.equals("news")?news("2026-01"):theme(true);input.put("attachmentIds",List.of(id(a),id(c)));
            JsonNode saved=b.create("/admin/"+resource,input);assertThat(saved.get("attachments").size()).isEqualTo(2);
            assertThat(saved.get("attachments").get(0).get("downloadUrl").asString()).isEqualTo(a.get("downloadUrl").asString());
            input.remove("attachmentIds");version(input,saved);var preserved=b.send("PUT","/admin/"+resource+"/"+id(saved),input,true);assertThat(preserved.statusCode()).isEqualTo(200);saved=b.json(preserved);
            assertThat(saved.get("attachments").size()).isEqualTo(2);
            input.put("attachmentIds",List.of(id(c),id(a)));version(input,saved);var reordered=b.send("PUT","/admin/"+resource+"/"+id(saved),input,true);assertThat(reordered.statusCode()).withFailMessage(reordered.body()).isEqualTo(200);saved=b.json(reordered);
            assertThat(saved.get("attachments").get(0).get("id").asString()).isEqualTo(id(c));
            assertThat(saved.get("attachments").get(1).get("id").asString()).isEqualTo(id(a));
            input.put("attachmentIds",List.of());version(input,saved);var cleared=b.send("PUT","/admin/"+resource+"/"+id(saved),input,true);assertThat(cleared.statusCode()).isEqualTo(200);
            assertThat(b.json(cleared).get("attachments").size()).isZero();
            var legacy=resource.equals("news")?news("2026-01"):theme(true);assertThat(b.create("/admin/"+resource,legacy).get("attachments").size()).isZero();
        }
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM attachment",Long.class)).isEqualTo(2);
        assertThat(new Browser().download("GET",publicDocument(a)).statusCode()).isEqualTo(404);
    }

    @Test void staleOrInvalidAttachmentAssociationWritesRollBackAtomically() throws Exception {
        Browser b=new Browser().ready();JsonNode a=document(b,"first.pdf"),deleted=document(b,"deleted.pdf");
        sql.update("UPDATE attachment SET deleted_at=CURRENT_TIMESTAMP WHERE id=?",Long.parseLong(id(deleted)));
        for(String resource:List.of("news","themes")) {
            var input=resource.equals("news")?news("2026-01"):theme(true);input.put("attachmentIds",List.of(id(a)));JsonNode saved=b.create("/admin/"+resource,input);
            for(var ids:List.of(List.of(id(a),id(a)),List.of("999999999"),List.of(id(deleted)))) {
                input.put("attachmentIds",ids);input.put("title","Must roll back");version(input,saved);
                var failed=b.send("PUT","/admin/"+resource+"/"+id(saved),input,true);assertThat(failed.statusCode()).withFailMessage(failed.body()).isEqualTo(400);
                JsonNode unchanged=detail(b,resource,saved);assertThat(unchanged.get("version")).isEqualTo(saved.get("version"));
                assertThat(unchanged.get("title")).isEqualTo(saved.get("title"));assertThat(unchanged.get("attachments").get(0).get("id").asString()).isEqualTo(id(a));
            }
            input.put("attachmentIds",List.of());version(input,saved);var good=b.send("PUT","/admin/"+resource+"/"+id(saved),input,true);assertThat(good.statusCode()).isEqualTo(200);
            input.put("attachmentIds",List.of(id(a)));assertThat(b.send("PUT","/admin/"+resource+"/"+id(saved),input,true).statusCode()).isEqualTo(409);
            assertThat(detail(b,resource,saved).get("attachments").size()).isZero();
        }
    }

    @Test void attachmentStorageFailuresDoNotSucceedOrExposePathsAndIoHasNoTransaction() throws Exception {
        Browser b=new Browser().ready();
        org.mockito.Mockito.doThrow(AttachmentStorage.unavailable()).when(attachmentStorage).put(org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.any(byte[].class),org.mockito.ArgumentMatchers.anyString());
        var failed=b.document(DocumentValidatorTests.pdf(),"failed.pdf",true);assertThat(failed.statusCode()).isEqualTo(503);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM attachment",Long.class)).isZero();
        org.mockito.Mockito.doAnswer(call->{assertThat(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()).isFalse();return call.callRealMethod();})
                .when(attachmentStorage).put(org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.any(byte[].class),org.mockito.ArgumentMatchers.anyString());
        JsonNode file=document(b,"good.pdf");
        org.mockito.Mockito.doAnswer(call->{assertThat(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()).isFalse();return call.callRealMethod();})
                .when(attachmentStorage).read(org.mockito.ArgumentMatchers.anyString());
        assertThat(b.download("GET",file.get("downloadUrl").asString()).statusCode()).isEqualTo(200);
        org.mockito.Mockito.doThrow(AttachmentStorage.unavailable()).when(attachmentStorage).read(org.mockito.ArgumentMatchers.anyString());
        var error=b.download("GET",file.get("downloadUrl").asString());assertThat(error.statusCode()).isEqualTo(503);
        assertThat(new String(error.body(),StandardCharsets.UTF_8)).contains("STORAGE_UNAVAILABLE").doesNotContain("C:","storage_key","attachments/");
    }

    @Test void attachmentMultipartLimitAndExplicitImageLimitRemainDistinct() throws Exception {
        Browser b=new Browser().ready();
        var tooLarge=b.document(new byte[20*1024*1024+1],"large.txt",true);assertThat(tooLarge.statusCode()).withFailMessage(tooLarge.body()).isEqualTo(413);
        assertThat(b.json(tooLarge).get("code").asString()).isEqualTo("UPLOAD_TOO_LARGE");
        assertThat(b.upload(new byte[5*1024*1024+1],"image/png").statusCode()).isEqualTo(413);
        assertThat(b.document("not a PDF".getBytes(StandardCharsets.UTF_8),"spoof.pdf",true).statusCode()).isEqualTo(400);
        var actual=b.document(DocumentValidatorTests.sample("hwpx"),"정상.hwpx",true);assertThat(actual.statusCode()).withFailMessage(actual.body()).isEqualTo(201);
    }

    @Test void newsAndThemesAcceptMoreThanOneHundredParticipantsOnCreateAndUpdate() throws Exception {
        Browser b=new Browser().ready(); var participants=new ArrayList<String>();
        for(int i=0;i<101;i++) participants.add(id(b.create("/admin/members",member(true))));
        for(String resource:List.of("news","themes")) {
            var input=resource.equals("news")?news("2026-01"):theme(true); input.put("memberIds",participants);
            JsonNode saved=b.create("/admin/"+resource,input);
            assertThat(saved.get("memberIds").size()).isEqualTo(101); assertThat(saved.get("members").size()).isEqualTo(101);
            var reversed=new ArrayList<>(participants); Collections.reverse(reversed); input.put("memberIds",reversed); version(input,saved);
            var response=b.send("PUT","/admin/"+resource+"/"+id(saved),input,true);
            assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(200); saved=b.json(response);
            assertThat(saved.get("memberIds").size()).isEqualTo(101);
            for(int i=0;i<101;i++) assertThat(saved.get("memberIds").get(i).asString()).isEqualTo(reversed.get(i));
            if(resource.equals("news")) saved=publish(b,saved);
            var publicDetail=b.json(b.send("GET","/public/"+resource+"/"+id(saved),null,false));
            assertThat(publicDetail.get("members").size()).isEqualTo(101);
        }
    }

    @Test void unlimitedParticipantsStillRejectDuplicateMissingAndDeletedReferencesAtomically() throws Exception {
        Browser b=new Browser().ready(); JsonNode live=b.create("/admin/members",member(true)),deleted=b.create("/admin/members",member(true));
        assertThat(b.send("DELETE","/admin/members/"+id(deleted)+"?version="+deleted.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        for(String resource:List.of("news","themes")) {
            var input=resource.equals("news")?news("2026-01"):theme(true); input.put("memberIds",List.of(id(live)));
            JsonNode saved=b.create("/admin/"+resource,input); version(input,saved);
            for(var invalid:List.of(List.of(id(live),id(live)),List.of(id(live),"999999999"),List.of(id(live),id(deleted)))) {
                input.put("memberIds",invalid); input.put("title","Must roll back");
                var failed=b.send("PUT","/admin/"+resource+"/"+id(saved),input,true);
                assertThat(failed.statusCode()).withFailMessage(failed.body()).isEqualTo(400);
                assertThat(b.json(failed).get("code").asString()).isEqualTo("VALIDATION_FAILED");
                var unchanged=detail(b,resource,saved);
                assertThat(unchanged.get("version")).isEqualTo(saved.get("version"));
                assertThat(unchanged.get("title")).isEqualTo(saved.get("title"));
                assertThat(unchanged.get("memberIds").size()).isEqualTo(1);
                assertThat(unchanged.get("memberIds").get(0).asString()).isEqualTo(id(live));
            }
        }
    }

    @Test void managedImageWidthRoundTripsAtBoundariesAndInvalidResizeKeepsIdentityAndUsage() throws Exception {
        Browser b=new Browser().ready(); JsonNode image=b.json(b.upload(png(),"image/png",false)); String imageId=id(image);
        var input=news("2026-01"); input.put("bodyImageIds",List.of(imageId));
        input.put("bodyHtml","<p>Before<img data-media-id='"+imageId+"' width='80' height='5' style='width:9999px' src='https://foreign/x'>After</p>");
        JsonNode saved=publish(b,b.create("/admin/news",input));
        for(String width:List.of("80","1600")) {
            if(width.equals("1600")) {
                input.put("bodyHtml","<p>Before<img data-media-id='"+imageId+"' width='1600' height='5' style='height:1px' src='javascript:bad'>After</p>");
                version(input,saved); var response=b.send("PUT","/admin/news/"+id(saved),input,true);
                assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(200); saved=b.json(response);
            }
            String html=saved.get("bodyHtml").asString(); var node=org.jsoup.Jsoup.parseBodyFragment(html).selectFirst("img");
            assertThat(node.attr("width")).isEqualTo(width); assertThat(node.attr("data-media-id")).isEqualTo(imageId);
            assertThat(node.attr("src")).isEqualTo(image.get("url").asString()); assertThat(html).doesNotContain("height", "style", "foreign", "javascript");
            assertThat(b.json(b.send("GET","/public/news/"+id(saved),null,false)).get("bodyHtml").asString()).isEqualTo(html);
            String stored=sql.queryForObject("SELECT body_html FROM news WHERE id=?",String.class,Long.parseLong(id(saved)));
            assertThat(stored).contains("data-media-id=\""+imageId+"\"").doesNotContain("src=",image.get("url").asString());
            assertThat(sql.queryForObject("SELECT count(*) FROM information_schema.columns WHERE lower(table_name)='media' AND lower(column_name)='url'",Integer.class)).isZero();
            assertThat(saved.get("bodyImageIds").size()).isEqualTo(1);
            assertThat(saved.get("coverImage").get("id").asString()).isEqualTo(imageId);
        }
        for(String width:List.of("79","1601","80px","50%","")) {
            input.put("bodyHtml","<p>Changed<img data-media-id='"+imageId+"' width='"+width+"' src='bad'></p>"); version(input,saved);
            var failed=b.send("PUT","/admin/news/"+id(saved),input,true); assertThat(failed.statusCode()).isEqualTo(400);
            assertThat(b.json(failed).get("code").asString()).isEqualTo("VALIDATION_FAILED");
            JsonNode unchanged=detail(b,"news",saved);
            assertThat(unchanged.get("version")).isEqualTo(saved.get("version")); assertThat(unchanged.get("bodyHtml")).isEqualTo(saved.get("bodyHtml"));
        }
        assertThat(b.send("DELETE","/admin/media/"+imageId+"?version="+image.get("version").asLong(),null,true).statusCode()).isEqualTo(409);
        input.put("bodyHtml","<p>Before<img data-media-id='"+imageId+"' src='data:bad' style='width:900px' height='100'>After</p>"); version(input,saved);
        var reset=b.send("PUT","/admin/news/"+id(saved),input,true); assertThat(reset.statusCode()).isEqualTo(200);
        assertThat(b.json(reset).get("bodyHtml").asString()).doesNotContain("width", "height", "style");
    }

    @Test void inlineManagedImagesRoundTripAtTheirTextPositionsAndReleaseUsageAfterRemoval() throws Exception {
        Browser b=new Browser().ready();
        JsonNode first=b.json(b.upload(png(),"image/png",false)),second=b.json(b.upload(png(),"image/png",false));
        var input=news("2026-01"); input.remove("bodyMarkdown");
        input.put("bodyImageIds",List.of(id(second),id(first)));
        input.put("bodyHtml","<p>Before<img data-media-id='"+id(second)+"' src='https://foreign/track' alt='Second' onerror='evil()'>After</p>"
                +"<p>Middle</p><img data-media-id='"+id(first)+"' src='javascript:evil()' alt='First' srcset='https://foreign/other'><p>End</p>");
        JsonNode saved=publish(b,b.create("/admin/news",input));
        String html=saved.get("bodyHtml").asString();
        assertThat(html).startsWith("<p>Before<img").contains("After</p><p>Middle</p><img").endsWith("<p>End</p>");
        assertThat(html).contains(second.get("url").asString(),first.get("url").asString()).doesNotContain("foreign","javascript:","onerror","srcset");
        assertThat(saved.get("bodyImages").size()).isEqualTo(2);
        assertThat(saved.get("bodyImageIds").get(0).asString()).isEqualTo(id(second));
        assertThat(saved.get("coverImageId").isNull()).isTrue();
        assertThat(saved.get("coverImage").get("id").asString()).isEqualTo(id(second));
        var publicDetail=b.json(b.send("GET","/public/news/"+id(saved),null,false));
        assertThat(publicDetail.get("bodyHtml").asString()).isEqualTo(html);
        assertThat(publicDetail.get("bodyImages").size()).isEqualTo(2);
        assertThat(b.json(b.send("GET","/public/news",null,false)).get("items").get(0).get("bodyHtml").asString()).isEqualTo(html);
        assertThat(b.send("DELETE","/admin/media/"+id(second)+"?version="+second.get("version").asLong(),null,true).statusCode()).isEqualTo(409);
        input.put("bodyHtml","<p>Kept text<img data-media-id='"+id(first)+"' src='data:image/png;base64,bad'></p>");
        input.put("bodyImageIds",List.of(id(first))); version(input,saved);
        var updated=b.send("PUT","/admin/news/"+id(saved),input,true); assertThat(updated.statusCode()).withFailMessage(updated.body()).isEqualTo(200);
        saved=b.json(updated);
        assertThat(saved.get("coverImage").get("id").asString()).isEqualTo(id(first));
        assertThat(b.send("DELETE","/admin/media/"+id(second)+"?version="+second.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        assertThat(b.send("DELETE","/admin/media/"+id(first)+"?version="+first.get("version").asLong(),null,true).statusCode()).isEqualTo(409);
    }

    @Test void inlineImagesRequireLiveSelectedMediaAndInvalidEditsRollBack() throws Exception {
        Browser b=new Browser().ready(); JsonNode selected=b.json(b.upload(png(),"image/png",false)),other=b.json(b.upload(png(),"image/png",false));
        var input=news("2026-01"); input.put("bodyImageIds",List.of(id(selected))); input.put("bodyHtml","<p>Original<img data-media-id='"+id(selected)+"' src='bad'></p>");
        JsonNode saved=b.create("/admin/news",input); version(input,saved);
        for(String image:List.of("<img src='https://foreign/x'>","<img data-media-id='"+id(other)+"' src='https://foreign/x'>",
                "<img data-media-id='999999999' src='data:image/png;base64,x'>")) {
            input.put("title","Must roll back"); input.put("bodyHtml","<p>Changed"+image+"</p>");
            assertThat(b.send("PUT","/admin/news/"+id(saved),input,true).statusCode()).isEqualTo(400);
            var unchanged=detail(b,"news",saved);
            assertThat(unchanged.get("version")).isEqualTo(saved.get("version"));
            assertThat(unchanged.get("title")).isEqualTo(saved.get("title"));
            assertThat(unchanged.get("bodyHtml")).isEqualTo(saved.get("bodyHtml"));
        }
        assertThat(b.send("DELETE","/admin/media/"+id(other)+"?version="+other.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
        input.remove("version"); input.put("bodyImageIds",List.of(id(other))); input.put("bodyHtml","<p>Deleted<img data-media-id='"+id(other)+"' src='bad'></p>");
        assertThat(b.send("POST","/admin/news",input,true).statusCode()).isEqualTo(400);
        input.put("bodyImageIds",List.of("999999999"));
        assertThat(b.send("POST","/admin/news",input,true).statusCode()).isEqualTo(400);
        input.put("bodyImageIds",List.of(id(selected),id(selected)));
        assertThat(b.send("POST","/admin/news",input,true).statusCode()).isEqualTo(400);
        input.put("bodyImageIds",List.of(id(selected))); input.put("bodyHtml","<img data-media-id='"+id(selected)+"' src='bad' alt='Not body text'>");
        JsonNode imageOnly=b.create("/admin/news",input);
        assertThat(b.send("PATCH","/admin/news/"+id(imageOnly)+"/status",map("status","PUBLISHED","version",imageOnly.get("version").asLong()),true).statusCode()).isEqualTo(400);
        var themeInput=theme(true); themeInput.put("descriptionHtml","<p>Theme text<img data-media-id='"+id(selected)+"' src='"+selected.get("url").asString()+"'></p>");
        assertThat(b.create("/admin/themes",themeInput).get("descriptionHtml").asString()).doesNotContain("<img");
    }

    @Test void memberOrderingPermutesWithinCanonicalRoleAndMembershipGroupsOnly() throws Exception {
        Browser b=new Browser().ready(); var canonical=new ArrayList<JsonNode>();
        int legacyOrder=100;
        for(String role:List.of("PROFESSOR","POSTDOC","PHD","MS","INTEGRATED","UNDERGRADUATE")) {
            for(String membership:List.of("CURRENT","ALUMNI")) {
                var firstInput=member(true); firstInput.put("role",role); firstInput.put("membershipStatus",membership); firstInput.put("sortOrder",legacyOrder--);
                var secondInput=member(false); secondInput.put("role",role); secondInput.put("membershipStatus",membership); secondInput.put("sortOrder",legacyOrder--);
                var first=b.create("/admin/members",firstInput); var second=b.create("/admin/members",secondInput);
                canonical.add(second); canonical.add(first);
            }
        }
        var response=b.send("PUT","/admin/members/order",map("items",canonical.stream().map(this::orderItem).toList()),true);
        assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(200);
        var persisted=new ArrayList<JsonNode>();
        for(int i=0;i<canonical.size();i++) {
            JsonNode returned=b.json(response).get("items").get(i); assertThat(id(returned)).isEqualTo(id(canonical.get(i)));
            assertThat(returned.get("sortOrder").asInt()).isEqualTo(i);
            persisted.add(detail(b,"members",canonical.get(i)));
        }
        for(int[] swap:List.of(new int[]{0,2},new int[]{1,4},new int[]{0,23})) {
            var invalid=new ArrayList<>(persisted); Collections.swap(invalid,swap[0],swap[1]);
            var failed=b.send("PUT","/admin/members/order",map("items",invalid.stream().map(this::orderItem).toList()),true);
            assertThat(failed.statusCode()).withFailMessage(failed.body()).isEqualTo(400);
            assertThat(b.json(failed).get("code").asString()).isEqualTo("VALIDATION_FAILED");
            assertThat(b.json(failed).get("detail").asString()).contains("same role and membership group");
        }
        for(int i=0;i<persisted.size();i++) {
            JsonNode unchanged=detail(b,"members",persisted.get(i));
            assertThat(unchanged.get("version")).isEqualTo(persisted.get(i).get("version"));
            assertThat(unchanged.get("sortOrder").asInt()).isEqualTo(i);
        }
        var changedInput=member(false); changedInput.put("role","UNDERGRADUATE"); changedInput.put("membershipStatus","ALUMNI"); changedInput.remove("sortOrder");
        version(changedInput,persisted.get(0));
        assertThat(b.send("PUT","/admin/members/"+id(persisted.get(0)),changedInput,true).statusCode()).isEqualTo(200);
        var stale=b.send("PUT","/admin/members/order",map("items",persisted.stream().map(this::orderItem).toList()),true);
        assertThat(stale.statusCode()).isEqualTo(409);
        assertThat(b.json(stale).get("code").asString()).isEqualTo("VERSION_CONFLICT");
    }

    @Test void richHtmlAndLegacyMarkdownCanEachBeSavedPublishedAndRead() throws Exception {
        Browser b=new Browser().ready();
        var input=news("2026-01"); input.remove("bodyMarkdown"); input.put("bodyHtml","<p style='text-align:center'><b>Rich</b><br>body</p><script>evil()</script>");
        JsonNode saved=publish(b,b.create("/admin/news",input));
        assertThat(saved.get("bodyMarkdown").asString()).isEmpty();
        assertThat(saved.get("bodyHtml").asString()).contains("<b>Rich</b>","text-align: center").doesNotContain("script","evil");
        var publicNews=b.json(b.send("GET","/public/news/"+id(saved),null,false));
        assertThat(publicNews.get("bodyHtml")).isEqualTo(saved.get("bodyHtml"));
        input.put("bodyMarkdown","Legacy **body**"); input.put("bodyHtml",null); version(input,saved);
        var updated=b.send("PUT","/admin/news/"+id(saved),input,true); assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(b.json(updated).get("bodyHtml").isNull()).isTrue();
        assertThat(b.json(updated).get("bodyMarkdown").asString()).isEqualTo("Legacy **body**");
        assertThat(publish(b,b.create("/admin/news",news("2026-01"))).get("bodyHtml").isNull()).isTrue();
        var themeInput=theme(true); themeInput.remove("descriptionMarkdown"); themeInput.put("descriptionHtml","<h2>Rich theme</h2><p><br></p>");
        var richTheme=b.create("/admin/themes",themeInput);
        assertThat(b.json(b.send("GET","/public/themes/"+id(richTheme),null,false)).get("descriptionHtml").asString()).contains("<h2>Rich theme</h2>","<p><br></p>");
        themeInput.put("descriptionHtml",null); themeInput.put("descriptionMarkdown","Legacy theme"); version(themeInput,richTheme);
        assertThat(b.send("PUT","/admin/themes/"+id(richTheme),themeInput,true).statusCode()).isEqualTo(200);
    }

    @Test void emptySelectedRichContentCannotPublishOrReplacePublishedContent() throws Exception {
        Browser b=new Browser().ready(); var input=news("2026-01"); input.put("bodyHtml","<p>&nbsp;<br></p>");
        JsonNode draft=b.create("/admin/news",input);
        assertThat(b.send("PATCH","/admin/news/"+id(draft)+"/status",map("status","PUBLISHED","version",draft.get("version").asLong()),true).statusCode()).isEqualTo(400);
        JsonNode published=publish(b,b.create("/admin/news",news("2026-01"))); version(input,published);
        assertThat(b.send("PUT","/admin/news/"+id(published),input,true).statusCode()).isEqualTo(400);
        assertThat(detail(b,"news",published).get("version")).isEqualTo(published.get("version"));
        var themeInput=theme(true); themeInput.put("descriptionHtml","<p><br></p>");
        assertThat(b.send("POST","/admin/themes",themeInput,true).statusCode()).isEqualTo(400);
        input.put("bodyHtml",null); input.put("bodyMarkdown","![](https://example.org/image.png)"); input.remove("version");
        draft=b.create("/admin/news",input);
        assertThat(b.send("PATCH","/admin/news/"+id(draft)+"/status",map("status","PUBLISHED","version",draft.get("version").asLong()),true).statusCode()).isEqualTo(400);
    }

    @Test void richTextRawAndVisibleLimitsAreEnforcedSeparately() throws Exception {
        Browser b=new Browser().ready(); var input=news("2026-01");
        input.put("bodyHtml","<p>"+"x".repeat(50001)+"</p>");
        assertThat(b.send("POST","/admin/news",input,true).statusCode()).isEqualTo(400);
        input.put("bodyHtml","<p>"+"x".repeat(50000)+"</p>"); b.create("/admin/news",input);
        input.put("bodyHtml","<br>".repeat(50001));
        assertThat(b.send("POST","/admin/news",input,true).statusCode()).isEqualTo(400);
        var t=theme(false); t.put("descriptionHtml","<p>"+"x".repeat(20001)+"</p>");
        assertThat(b.send("POST","/admin/themes",t,true).statusCode()).isEqualTo(400);
        t.put("descriptionHtml","<br>".repeat(20001));
        assertThat(b.send("POST","/admin/themes",t,true).statusCode()).isEqualTo(400);
    }

    @Test void catalogueOrderingIncludesHiddenAndAlumniAndRejectsEveryInvalidSnapshotAtomically() throws Exception {
        Browser b=new Browser().ready();
        for(String resource:List.of("members","themes")) {
            Map<String,Object> firstInput=resource.equals("members")?member(true):theme(true);
            if(resource.equals("members")) firstInput.put("membershipStatus","ALUMNI");
            firstInput.put("sortOrder",7);
            JsonNode first=b.create("/admin/"+resource,firstInput);
            Map<String,Object> hiddenInput=resource.equals("members")?member(false):theme(false);
            hiddenInput.remove("sortOrder"); if(resource.equals("members")) hiddenInput.put("membershipStatus","ALUMNI");
            JsonNode second=b.create("/admin/"+resource,hiddenInput);
            assertThat(second.get("sortOrder").asInt()).isEqualTo(8);
            String path="/admin/"+resource+"/order";
            for(var items:List.of(List.of(orderItem(first)),List.of(orderItem(first),orderItem(first)),
                    List.of(orderItem(first),map("id",id(second),"version",second.get("version").asLong()+1)),
                    List.of(orderItem(first),map("id","999999999","version",0)))) {
                var failed=b.send("PUT",path,map("items",items),true);
                assertThat(failed.statusCode()).withFailMessage(failed.body()).isEqualTo(409);
                assertThat(b.json(failed).get("code").asString()).isEqualTo("VERSION_CONFLICT");
                assertThat(detail(b,resource,first).get("version")).isEqualTo(first.get("version"));
                assertThat(detail(b,resource,first).get("sortOrder").asInt()).isEqualTo(7);
            }
            var response=b.send("PUT",path,map("items",List.of(orderItem(second),orderItem(first))),true);
            assertThat(response.statusCode()).withFailMessage(response.body()).isEqualTo(200);
            var items=b.json(response).get("items");
            assertThat(items.get(0).get("id").asString()).isEqualTo(id(second));
            assertThat(items.get(0).get("sortOrder").asInt()).isZero();
            assertThat(items.get(0).get("version").asLong()).isGreaterThan(second.get("version").asLong());
            first=detail(b,resource,first); second=detail(b,resource,second);
            assertThat(first.get("sortOrder").asInt()).isEqualTo(1);
            assertThat(b.send("PUT",path,map("items",List.of(orderItem(second),map("id",id(first),"version",0))),true).statusCode()).isEqualTo(409);
            hiddenInput.put("version",second.get("version").asLong());
            var updated=b.send("PUT","/admin/"+resource+"/"+id(second),hiddenInput,true);
            assertThat(updated.statusCode()).isEqualTo(200); assertThat(b.json(updated).get("sortOrder").asInt()).isZero();
            Map<String,Object> thirdInput=resource.equals("members")?member(true):theme(true); thirdInput.remove("sortOrder");
            JsonNode third=b.create("/admin/"+resource,thirdInput); assertThat(third.get("sortOrder").asInt()).isEqualTo(2);
            assertThat(b.send("PUT",path,map("items",List.of(orderItem(second),orderItem(first))),true).statusCode()).isEqualTo(409);
            assertThat(detail(b,resource,third).get("sortOrder").asInt()).isEqualTo(2);
        }
    }

    @Test void orderingIsProtectedByPasswordGuardAndCsrf() throws Exception {
        Browser b=new Browser(); b.login("0000");
        for(String resource:List.of("members","themes")) {
            assertThat(b.send("PUT","/admin/"+resource+"/order",map("items",List.of()),true).statusCode()).isEqualTo(403);
        }
        b.send("PUT","/auth/password",map("currentPassword","0000","newPassword",PASSWORD),true); b.login(PASSWORD);
        for(String resource:List.of("members","themes")) {
            assertThat(b.send("PUT","/admin/"+resource+"/order",map("items",List.of()),false).statusCode()).isEqualTo(403);
            assertThat(b.send("PUT","/admin/"+resource+"/order",map("items",List.of()),true).statusCode()).isEqualTo(200);
        }
    }

    @Test void omittedOrderStartsAtZeroAppendsAfterExplicitOrderAndIgnoresDeletedItems() throws Exception {
        Browser b=new Browser().ready();
        for(String resource:List.of("members","themes")) {
            Map<String,Object> input=resource.equals("members")?member(true):theme(true); input.remove("sortOrder");
            JsonNode first=b.create("/admin/"+resource,input);
            assertThat(first.get("sortOrder").asInt()).isZero();
            input.put("sortOrder",99); JsonNode removed=b.create("/admin/"+resource,input);
            assertThat(removed.get("sortOrder").asInt()).isEqualTo(99);
            assertThat(b.send("DELETE","/admin/"+resource+"/"+id(removed)+"?version="+removed.get("version").asLong(),null,true).statusCode()).isEqualTo(204);
            input.remove("sortOrder"); JsonNode appended=b.create("/admin/"+resource,input);
            assertThat(appended.get("sortOrder").asInt()).isEqualTo(1);
            var response=b.send("PUT","/admin/"+resource+"/order",map("items",List.of(orderItem(appended),orderItem(first))),true);
            assertThat(response.statusCode()).isEqualTo(200);
            var list=b.json(b.send("GET","/admin/"+resource,null,false)).get("items");
            assertThat(list.get(0).get("id").asString()).isEqualTo(id(appended));
            assertThat(list.get(1).get("id").asString()).isEqualTo(id(first));
        }
    }

    @Test void concurrentCatalogueOrdersHaveOneWinnerAndReturnPersistedVersions() throws Exception {
        Browser one=new Browser().ready(),two=new Browser(); two.login(PASSWORD);
        for(String resource:List.of("members","themes")) {
            JsonNode a=one.create("/admin/"+resource,resource.equals("members")?member(true):theme(true));
            JsonNode b=one.create("/admin/"+resource,resource.equals("members")?member(false):theme(false));
            var start=new java.util.concurrent.CountDownLatch(1);
            try(var pool=java.util.concurrent.Executors.newFixedThreadPool(2)) {
                var first=pool.submit(()->{start.await(); return one.send("PUT","/admin/"+resource+"/order",map("items",List.of(orderItem(a),orderItem(b))),true);});
                var second=pool.submit(()->{start.await(); return two.send("PUT","/admin/"+resource+"/order",map("items",List.of(orderItem(b),orderItem(a))),true);});
                start.countDown(); var responses=List.of(first.get(),second.get());
                assertThat(responses.stream().map(HttpResponse::statusCode).toList()).containsExactlyInAnyOrder(200,409);
                JsonNode winner=one.json(responses.stream().filter(r->r.statusCode()==200).findFirst().orElseThrow()).get("items");
                for(JsonNode item:winner) {
                    var saved=detail(one,resource,item);
                    assertThat(saved.get("version")).isEqualTo(item.get("version"));
                    assertThat(saved.get("sortOrder")).isEqualTo(item.get("sortOrder"));
                }
            }
        }
    }

    @Test void concurrentAppendsReserveDistinctLastPositionsEvenForAnEmptyCatalogue() throws Exception {
        Browser one=new Browser().ready(),two=new Browser(); two.login(PASSWORD);
        for(String resource:List.of("members","themes")) {
            Map<String,Object> input=resource.equals("members")?member(false):theme(false); input.remove("sortOrder");
            var start=new java.util.concurrent.CountDownLatch(1);
            try(var pool=java.util.concurrent.Executors.newFixedThreadPool(2)) {
                var first=pool.submit(()->{start.await(); return one.create("/admin/"+resource,input);});
                var second=pool.submit(()->{start.await(); return two.create("/admin/"+resource,input);});
                start.countDown();
                assertThat(List.of(first.get().get("sortOrder").asInt(),second.get().get("sortOrder").asInt())).containsExactlyInAnyOrder(0,1);
            }
        }
    }

    @Test void newsThumbnailsFollowSelectedImagesWithoutPersistingImplicitCoverAndUploadsNeedNoMetadata() throws Exception {
        Browser b=new Browser().ready(); var upload=b.upload(png(),"image/png",false);
        assertThat(upload.statusCode()).isEqualTo(201); String first=id(b.json(upload));
        assertThat(b.json(upload).get("altText").asString()).isEmpty();
        String second=id(b.json(b.upload(png(),"image/png",false)));
        var input=news("2026-01"); input.put("bodyImageIds",List.of(second,first));
        JsonNode saved=b.create("/admin/news",input);
        assertThat(saved.get("coverImageId").isNull()).isTrue();
        assertThat(saved.get("coverImage").get("id").asString()).isEqualTo(second);
        saved=publish(b,saved);
        assertThat(b.json(b.send("GET","/public/news/"+id(saved),null,false)).get("coverImage").get("id").asString()).isEqualTo(second);
        assertThat(b.json(b.send("GET","/public/news",null,false)).get("items").get(0).get("coverImage").get("id").asString()).isEqualTo(second);
        assertThat(b.json(b.send("GET","/public/home",null,false)).get("news").get(0).get("coverImage").get("id").asString()).isEqualTo(second);
        input.put("bodyImageIds",List.of(first,second)); version(input,saved);
        saved=b.json(b.send("PUT","/admin/news/"+id(saved),input,true));
        assertThat(saved.get("coverImage").get("id").asString()).isEqualTo(first);
        input.put("coverImageId",second); version(input,saved);
        saved=b.json(b.send("PUT","/admin/news/"+id(saved),input,true));
        assertThat(saved.get("coverImageId").asString()).isEqualTo(second);
        assertThat(saved.get("coverImage").get("id").asString()).isEqualTo(second);
        assertThat(saved.get("bodyImageIds").size()).isEqualTo(2);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM news_image WHERE news_id=?",Integer.class,Long.parseLong(id(saved)))).isEqualTo(2);
        assertThat(b.send("DELETE","/admin/media/"+first+"?version=0",null,true).statusCode()).isEqualTo(409);
        var settings=b.json(b.send("GET","/admin/site-settings",null,false));
        var site=map("labName",settings.get("labName").asString(),"affiliation",settings.get("affiliation").asString(),"headline",settings.get("headline").asString(),
                "introduction",settings.get("introduction").asString(),"heroImageId",null,"heroImageAlt","","featuredThemeIds",List.of(),"featuredNewsIds",List.of(id(saved)),"version",settings.get("version").asLong());
        assertThat(b.send("PUT","/admin/site-settings",site,true).statusCode()).isEqualTo(200);
        assertThat(b.json(b.send("GET","/public/home",null,false)).get("news").get(0).get("coverImage").get("id").asString()).isEqualTo(second);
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
        assertThat(accounts.bootstrap()).isFalse(); assertThat(new Browser().login(PASSWORD).statusCode()).isEqualTo(200);
    }
    @Test void passwordPolicyAndGenericFailuresAndDatabaseRateLimit() throws Exception {
        Browser b=new Browser(); assertThat(b.login("0000").statusCode()).isEqualTo(200);
        for(String password:List.of("","        ","\t".repeat(8),"\u2003".repeat(8),"short","0000","x".repeat(65),"한".repeat(25))) {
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
        var site=map("labName","Example HnV Lab","affiliation","Example university","headline","Example headline","introduction","Example introduction.","heroImageId",null,"heroImageAlt","","featuredThemeIds",List.of(),"featuredNewsIds",List.of(id(newest)),"version",0);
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
        jobs.cleanUp(); assertThat(sql.queryForObject("SELECT COUNT(*) FROM storage_task",Long.class)).isZero();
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
        var input=map("labName",site.get("labName").asString(),"affiliation",site.get("affiliation").asString(),"headline",site.get("headline").asString(),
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
        org.mockito.Mockito.doThrow(new CustomException(ErrorCode.STORAGE_UNAVAILABLE,"Simulated storage outage")).doCallRealMethod().when(storage).delete(key);
        jobs.cleanUp();
        assertThat(sql.queryForObject("SELECT attempts FROM storage_task WHERE id=?",Integer.class,task)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT next_attempt FROM storage_task WHERE id=?",java.sql.Timestamp.class,task).toInstant()).isAfter(Instant.now());
        sql.update("UPDATE storage_task SET next_attempt=? WHERE id=?",java.sql.Timestamp.from(Instant.now().minusSeconds(1)),task);
        jobs.cleanUp(); assertThat(sql.queryForObject("SELECT COUNT(*) FROM storage_task WHERE id=?",Long.class,task)).isZero();
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM media",Long.class)).isZero();
    }
    @Test void blankReplacementPreservesCredentialsAndEveryExistingSession() throws Exception {
        Browser one=new Browser(),two=new Browser();
        assertThat(one.login("0000").statusCode()).isEqualTo(200); assertThat(two.login("0000").statusCode()).isEqualTo(200);
        long before=sql.queryForObject("SELECT credential_version FROM admin_account",Long.class);
        var result=one.send("PUT","/auth/password",Map.of("currentPassword","0000","newPassword","        "),true);
        assertThat(result.statusCode()).isEqualTo(400); assertThat(one.json(result).get("code").asString()).isEqualTo("PASSWORD_POLICY_VIOLATION");
        assertThat(result.headers().allValues("Set-Cookie")).noneMatch(c->c.contains("Max-Age=0"));
        assertThat(sql.queryForObject("SELECT credential_version FROM admin_account",Long.class)).isEqualTo(before);
        for(Browser b:List.of(one,two)) assertThat(b.json(b.send("GET","/auth/me",null,false)).get("requiresPasswordChange").asBoolean()).isTrue();
        assertThat(new Browser().login("0000").statusCode()).isEqualTo(200);
        var blankLogin=new Browser().login("        "); assertThat(blankLogin.statusCode()).isEqualTo(401);
        assertThat(one.json(blankLogin).get("code").asString()).isEqualTo("LOGIN_FAILED");
    }
    @Test void caseInsensitiveDatabaseCannotExpandLoginGuessBudget() throws Exception {
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM admin_account WHERE login_id='ADMIN'",Long.class)).isEqualTo(1);
        Browser b=new Browser();
        for(String spelling:List.of("admin","Admin","aDmin","adMin","admIn")) {
            assertThat(b.send("POST","/auth/login",Map.of("loginId",spelling,"password","wrong"),true).statusCode()).isEqualTo(401);
        }
        assertThat(b.login("0000").statusCode()).isEqualTo(429);
        sql.update("DELETE FROM login_attempt WHERE bucket_key<>'mutex'");
        assertThat(b.send("POST","/auth/login",Map.of("loginId","ADMIN","password","0000"),true).statusCode()).isEqualTo(401);
        assertThat(b.login("0000").statusCode()).isEqualTo(200);
    }
    @Test void blockedAddressesStopCreatingBucketsAndExpiredRowsAreCollected() {
        for(int i=0;i<50;i++) assertThat(loginStatus("unknown_"+i,"wrong","203.0.113.5")).isEqualTo(i<30?401:429);
        long count=sql.queryForObject("SELECT COUNT(*) FROM login_attempt",Long.class);
        assertThat(count).isEqualTo(32);
        for(int i=50;i<100;i++) assertThat(loginStatus("unknown_"+i,"wrong","203.0.113.5")).isEqualTo(429);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM login_attempt",Long.class)).isEqualTo(count);
        sql.update("UPDATE login_attempt SET window_start=?,blocked_until=NULL WHERE bucket_key<>'mutex'",java.sql.Timestamp.from(Instant.now().minusSeconds(1900)));
        sql.update("INSERT INTO login_attempt(bucket_key,window_start,failures,blocked_until) VALUES ('blocked-old',?,5,?)",java.sql.Timestamp.from(Instant.now().minusSeconds(1900)),java.sql.Timestamp.from(Instant.now().plusSeconds(900)));
        assertThat(attempts.deleteExpired()).isEqualTo(31);
        assertThat(sql.queryForList("SELECT bucket_key FROM login_attempt",String.class)).containsExactlyInAnyOrder("mutex","blocked-old");
    }
    void seedBuckets(int count,boolean blocked) {
        var now=Instant.now(); var rows=new ArrayList<Object[]>();
        for(int i=0;i<count;i++) rows.add(new Object[]{"seed-"+i,java.sql.Timestamp.from(now),blocked?5:1,blocked?java.sql.Timestamp.from(now.plusSeconds(900)):null});
        sql.batchUpdate("INSERT INTO login_attempt(bucket_key,window_start,failures,blocked_until) VALUES (?,?,?,?)",rows);
    }
    @Test void fullBucketTableEvictsCountersWithoutLockingOutNewAddresses() {
        // The address row exists already, is the weakest eviction candidate, and filling the pair row triggers eviction.
        assertThat(loginStatus("admin","0000","198.51.100.99")).isEqualTo(200);
        sql.update("UPDATE login_attempt SET window_start=? WHERE bucket_key<>'mutex'",java.sql.Timestamp.from(Instant.now().minusSeconds(600)));
        seedBuckets((int)LoginAttemptService.MAX_BUCKETS-2,false);
        assertThat(loginStatus("unknown","wrong","198.51.100.99")).isEqualTo(401);
        assertThat(loginStatus("admin","0000","198.51.100.7")).isEqualTo(200);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM login_attempt",Long.class)).isLessThanOrEqualTo(LoginAttemptService.MAX_BUCKETS+1);
    }
    @Test void fullTableOfActiveBlocksFailsClosedAndKeepsEveryBlock() {
        seedBuckets((int)LoginAttemptService.MAX_BUCKETS,true);
        assertThat(loginStatus("admin","0000","198.51.100.99")).isEqualTo(429);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM login_attempt",Long.class)).isEqualTo(LoginAttemptService.MAX_BUCKETS+1);
    }
    @Test void malformedHttpRequestsHaveClientStatusesAndMethodAllowHeaders() throws Exception {
        Browser b=new Browser().ready();
        var method=b.send("DELETE","/admin/news",null,true);
        assertThat(method.statusCode()).isEqualTo(405); assertThat(method.headers().firstValue("Allow").orElse("")).contains("GET","POST");
        assertThat(b.json(method).get("code").asString()).isEqualTo("METHOD_NOT_ALLOWED");
        assertThat(b.send("PATCH","/admin/members/1",Map.of(),true).statusCode()).isEqualTo(405);
        assertThat(b.raw("POST","/auth/login","text/plain","{} ").statusCode()).isEqualTo(415);
        assertThat(b.raw("POST","/admin/media","application/json","{}").statusCode()).isEqualTo(415);
        var multipart=b.raw("POST","/admin/media","multipart/form-data","broken multipart");
        assertThat(multipart.statusCode()).isEqualTo(400); assertThat(b.json(multipart).get("code").asString()).isEqualTo("INVALID_MULTIPART");
        var oversized=b.upload(new byte[5*1024*1024+1],"image/png");
        assertThat(oversized.statusCode()).isEqualTo(413); assertThat(b.json(oversized).get("code").asString()).isEqualTo("UPLOAD_TOO_LARGE");
        var pixels=b.upload(ImageProcessorTests.largeJpegHeader(),"image/jpeg");
        assertThat(pixels.statusCode()).isEqualTo(413); assertThat(b.json(pixels).get("code").asString()).isEqualTo("IMAGE_PIXEL_LIMIT");
    }
    @Test void retryableDatabaseLockFailureIsSeparateFromStaleVersions() throws Exception {
        Browser b=new Browser().ready(); JsonNode saved=b.create("/admin/news",news("2026-01"));
        org.mockito.Mockito.doThrow(new org.springframework.dao.CannotAcquireLockException("Simulated deadlock"))
            .when(locker).lock(News.class,Long.parseLong(id(saved)));
        var input=version(news("2026-01"),saved); input.put("title","Must roll back");
        var response=b.send("PUT","/admin/news/"+id(saved),input,true);
        assertThat(response.statusCode()).isEqualTo(503); assertThat(b.json(response).get("code").asString()).isEqualTo("WRITE_RETRY_REQUIRED");
        assertThat(b.json(response).get("retryable").asBoolean()).isTrue(); assertThat(response.headers().firstValue("Retry-After")).contains("1");
        var unchanged=b.json(b.send("GET","/admin/news/"+id(saved),null,false));
        assertThat(unchanged.get("title").asString()).isEqualTo("Example news"); assertThat(unchanged.get("version")).isEqualTo(saved.get("version"));
    }
    @Test void contentLinkedToMembersWithPhotosCanBeSavedAndRead() throws Exception {
        Browser b=new Browser().ready(); String photo=id(b.json(b.upload(png(),"image/png")));
        var memberInput=member(true); memberInput.put("photoId",photo); String member=id(b.create("/admin/members",memberInput));
        var themeInput=theme(true); themeInput.put("memberIds",List.of(member)); themeInput.put("imageId",photo);
        JsonNode theme=b.create("/admin/themes",themeInput);
        assertThat(theme.get("members").get(0).get("photoId").asString()).isEqualTo(photo);
        var newsInput=news("2026-01"); newsInput.put("memberIds",List.of(member)); newsInput.put("themeIds",List.of(id(theme)));
        JsonNode news=b.create("/admin/news",newsInput);
        assertThat(news.get("members").get(0).get("photo").get("id").asString()).isEqualTo(photo);
        assertThat(news.get("themes").get(0).get("imageId").asString()).isEqualTo(photo);
    }
    void due(long task) { sql.update("UPDATE storage_task SET next_attempt=?,claim_until=NULL WHERE id=?",java.sql.Timestamp.from(Instant.now().minusSeconds(1)),task); }
    @Test void storageIoHasNoTransactionAndClaimedCleanupFencesUploadCompletion() throws Exception {
        String key=UUID.randomUUID()+".png"; long task=jobs.prepareUpload(key); storage.put(key,png(),"image/png"); due(task);
        var entered=new java.util.concurrent.CountDownLatch(1); var release=new java.util.concurrent.CountDownLatch(1);
        org.mockito.Mockito.doAnswer(call->{
            assertThat(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            entered.countDown(); assertThat(release.await(10,java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            return call.callRealMethod();
        }).when(storage).delete(key);
        try(var pool=java.util.concurrent.Executors.newSingleThreadExecutor()) {
            var cleanup=pool.submit(()->jobs.cleanUp());
            try {
                assertThat(entered.await(10,java.util.concurrent.TimeUnit.SECONDS)).isTrue();
                assertThatThrownBy(()->media.completeUpload(task,uploaded(key)))
                    .isInstanceOf(CustomException.class).extracting(e->((CustomException)e).getErrorCode()).isEqualTo(ErrorCode.STORAGE_UNAVAILABLE);
                assertThat(jobs.prepareUpload(UUID.randomUUID()+".png")).isPositive();
                assertThat(sql.queryForObject("SELECT COUNT(*) FROM media",Long.class)).isZero();
            } finally { release.countDown(); }
            cleanup.get(10,java.util.concurrent.TimeUnit.SECONDS);
        }
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM storage_task WHERE id=?",Long.class,task)).isZero();
    }
    @Test void completedUploadCannotBeClaimedAndStaleClaimsCannotAcknowledgeNewWork() throws Exception {
        String kept=UUID.randomUUID()+".png"; long upload=jobs.prepareUpload(kept); storage.put(kept,png(),"image/png");
        assertThat(media.completeUpload(upload,uploaded(kept)).media().id()).isNotNull();
        assertThat(claims.claimNext()).isEmpty(); jobs.cleanUp(); org.mockito.Mockito.verify(storage,org.mockito.Mockito.never()).delete(kept);
        String key=UUID.randomUUID()+".png"; long task=jobs.prepareUpload(key); storage.put(key,png(),"image/png"); due(task);
        var first=claims.claimNext().orElseThrow(); assertThat(claims.claimNext()).isEmpty();
        due(task); var second=claims.claimNext().orElseThrow(); assertThat(second.token()).isNotEqualTo(first.token());
        claims.complete(first,true);
        assertThat(sql.queryForObject("SELECT claim_token FROM storage_task WHERE id=?",String.class,task)).isEqualTo(second.token());
        claims.complete(second,false);
        assertThat(sql.queryForObject("SELECT attempts FROM storage_task WHERE id=?",Integer.class,task)).isEqualTo(1);
        assertThatThrownBy(()->media.completeUpload(task,uploaded(key))).isInstanceOf(CustomException.class);
        due(task); jobs.cleanUp(); assertThat(sql.queryForObject("SELECT COUNT(*) FROM storage_task WHERE id=?",Long.class,task)).isZero();
        claims.complete(first,true); // Duplicate/stale acknowledgements are harmless after deletion.
    }
}
