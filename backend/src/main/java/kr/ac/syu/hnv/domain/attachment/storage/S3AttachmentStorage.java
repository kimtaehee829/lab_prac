package kr.ac.syu.hnv.domain.attachment.storage;

import kr.ac.syu.hnv.domain.attachment.service.DocumentValidator;
import org.springframework.core.env.Environment;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import java.net.URI;
import java.time.Duration;

/** Authenticated server retrieval only; no public or presigned object URLs are returned. */
public class S3AttachmentStorage implements AttachmentStorage, AutoCloseable {
    private final S3Client client;
    private final String bucket;
    public S3AttachmentStorage(Environment environment) {
        String endpoint = required(environment, "endpoint");
        URI uri = URI.create(endpoint);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null) throw new IllegalStateException("Attachment storage endpoint must use HTTPS.");
        bucket = required(environment, "bucket");
        client = S3Client.builder().endpointOverride(uri).region(Region.of(required(environment, "region")))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(required(environment, "access-key"), required(environment, "secret-key"))))
                .httpClientBuilder(UrlConnectionHttpClient.builder().connectionTimeout(Duration.ofSeconds(10)).socketTimeout(Duration.ofSeconds(30)))
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofMinutes(2)).apiCallAttemptTimeout(Duration.ofSeconds(45)))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build()).build();
    }
    public void put(String key, byte[] bytes, String contentType) {
        AttachmentStorage.requireKey(key);
        try {
            client.putObject(r -> r.bucket(bucket).key("attachments/" + key).contentType(contentType).acl(ObjectCannedACL.PRIVATE), RequestBody.fromBytes(bytes));
        } catch (Exception e) { throw AttachmentStorage.unavailable(); }
    }
    public byte[] read(String key) {
        AttachmentStorage.requireKey(key);
        try (var input = client.getObject(r -> r.bucket(bucket).key("attachments/" + key))) {
            byte[] bytes = input.readNBytes(DocumentValidator.MAX_BYTES + 1);
            if (bytes.length > DocumentValidator.MAX_BYTES) throw AttachmentStorage.unavailable();
            return bytes;
        } catch (Exception e) { throw AttachmentStorage.unavailable(); }
    }
    public void close() { client.close(); }
    private static String required(Environment environment, String name) {
        String value = environment.getProperty("hnv.storage." + name);
        if (value == null || value.isBlank()) throw new IllegalStateException("Document storage configuration is missing (" + name + ").");
        return value;
    }
}
