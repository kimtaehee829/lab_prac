package kr.ac.syu.hnv.domain.media.storage;

import kr.ac.syu.hnv.global.common.Texts;

import org.springframework.core.env.Environment;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;
import java.time.Duration;

/** 운영용 S3 호환 저장소. 설정이 빠졌거나 HTTPS가 아니면 생성에 실패한다. */
public class S3ImageStorage implements ImageStorage, AutoCloseable {

    private final S3Client client;
    private final String bucket;
    private final String publicUrl;

    public S3ImageStorage(Environment environment) {
        String endpoint = required(environment, "endpoint");
        this.bucket = required(environment, "bucket");
        this.publicUrl = required(environment, "public-url").replaceAll("/$", "");
        requireHttps(endpoint);
        requireHttps(publicUrl);
        this.client = S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(required(environment, "region")))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(
                        required(environment, "access-key"), required(environment, "secret-key"))))
                .httpClientBuilder(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(10))
                        .socketTimeout(Duration.ofSeconds(30)))
                .overrideConfiguration(configuration -> configuration
                        .apiCallTimeout(Duration.ofMinutes(2))
                        .apiCallAttemptTimeout(Duration.ofSeconds(45)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        try {
            client.putObject(request -> request.bucket(bucket).key(key).contentType(contentType),
                    RequestBody.fromBytes(bytes));
        } catch (Exception e) {
            throw ImageStorage.unavailable();
        }
    }

    @Override
    public void delete(String key) {
        try {
            client.deleteObject(request -> request.bucket(bucket).key(key));
        } catch (Exception e) {
            throw ImageStorage.unavailable();
        }
    }

    @Override
    public String url(String key) {
        return publicUrl + "/" + key;
    }

    @Override
    public void close() {
        client.close();
    }

    static void requireHttps(String raw) {
        URI uri = URI.create(raw);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalStateException("External storage URLs must be HTTPS URLs without credentials, query or fragment.");
        }
    }

    private static String required(Environment environment, String name) {
        String value = environment.getProperty("hnv.storage." + name);
        if (Texts.isBlank(value)) {
            throw new IllegalStateException("Production external image storage is not configured (" + name + ").");
        }
        return value;
    }
}
