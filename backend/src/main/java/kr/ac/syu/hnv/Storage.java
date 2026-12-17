package kr.ac.syu.hnv;

import java.io.IOException;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.config.annotation.*;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.*;

public interface Storage {
    void put(String key,byte[] bytes,String contentType);
    void delete(String key);
    String url(String key);
    class Disk implements Storage {
        final Path root; final String publicUrl;
        Disk(String directory,String publicUrl) {
            this.root=Path.of(directory).toAbsolutePath().normalize(); this.publicUrl=publicUrl.replaceAll("/$","");
            try { Files.createDirectories(root); } catch(IOException e) { throw new IllegalStateException("Local storage directory is unavailable."); }
        }
        Path path(String key) { if(!key.matches("[a-f0-9-]{36}\\.(jpg|png|webp)")) throw new IllegalArgumentException("Invalid storage key"); return root.resolve(key); }
        public void put(String key,byte[] bytes,String type) {
            try { Files.write(path(key),bytes,StandardOpenOption.CREATE_NEW); } catch(IOException e) { throw new ApiProblem(503,"STORAGE_UNAVAILABLE","Image storage is unavailable."); }
        }
        public void delete(String key) {
            try { Files.deleteIfExists(path(key)); } catch(IOException e) { throw new ApiProblem(503,"STORAGE_UNAVAILABLE","Image storage is unavailable."); }
        }
        public String url(String key) { return publicUrl+"/"+key; }
    }
    class S3 implements Storage,AutoCloseable {
        final S3Client client; final String bucket; final String publicUrl;
        S3(Environment e) {
            String endpoint=required(e,"endpoint"); bucket=required(e,"bucket"); publicUrl=required(e,"public-url").replaceAll("/$","");
            checkHttps(endpoint); checkHttps(publicUrl);
            client=S3Client.builder().endpointOverride(URI.create(endpoint)).region(Region.of(required(e,"region")))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(required(e,"access-key"),required(e,"secret-key"))))
                .httpClientBuilder(UrlConnectionHttpClient.builder().connectionTimeout(java.time.Duration.ofSeconds(10)).socketTimeout(java.time.Duration.ofSeconds(30)))
                .overrideConfiguration(c->c.apiCallTimeout(java.time.Duration.ofMinutes(2)).apiCallAttemptTimeout(java.time.Duration.ofSeconds(45)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build()).build();
        }
        static String required(Environment e,String name) {
            String value=e.getProperty("hnv.storage."+name);
            if(value==null||value.isBlank()) throw new IllegalStateException("Production external image storage is not configured ("+name+")."); return value;
        }
        static void checkHttps(String raw) {
            URI uri=URI.create(raw);
            if(!"https".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||uri.getQuery()!=null||uri.getFragment()!=null)
                throw new IllegalStateException("External storage URLs must be HTTPS URLs without credentials, query or fragment.");
        }
        public void put(String key,byte[] bytes,String type) {
            try { client.putObject(r->r.bucket(bucket).key(key).contentType(type),RequestBody.fromBytes(bytes)); }
            catch(Exception e) { throw new ApiProblem(503,"STORAGE_UNAVAILABLE","Image storage is unavailable."); }
        }
        public void delete(String key) {
            try { client.deleteObject(r->r.bucket(bucket).key(key)); }
            catch(Exception e) { throw new ApiProblem(503,"STORAGE_UNAVAILABLE","Image storage is unavailable."); }
        }
        public String url(String key) { return publicUrl+"/"+key; }
        public void close() { client.close(); }
    }
}

@Configuration
class StorageConfig implements WebMvcConfigurer {
    final Environment env;
    StorageConfig(Environment env) { this.env=env; }
    boolean local() { return env.matchesProfiles("local","test"); }
    @Bean Storage storage() {
        if(local()) return new Storage.Disk(env.getProperty("hnv.storage.directory","./var/media"),env.getProperty("hnv.storage.public-url","http://localhost:8080/media"));
        return new Storage.S3(env);
    }
    @Override public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if(local()) {
            String location=Path.of(env.getProperty("hnv.storage.directory","./var/media")).toAbsolutePath().normalize().toUri().toString();
            registry.addResourceHandler("/media/**").addResourceLocations(location.endsWith("/")?location:location+"/").setCachePeriod(0);
        }
    }
}
