package kr.ac.syu.hnv.global.config;

import kr.ac.syu.hnv.domain.attachment.storage.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import java.nio.file.Path;

@Configuration
public class AttachmentStorageConfig {
    @Bean
    public AttachmentStorage attachmentStorage(Environment environment) {
        if (environment.matchesProfiles("local", "test")) {
            Path imageRoot = Path.of(environment.getProperty("hnv.storage.directory", "./var/media")).toAbsolutePath().normalize();
            Path root = Path.of(environment.getProperty("hnv.attachments.directory", imageRoot.resolveSibling("attachments").toString()));
            return new LocalAttachmentStorage(root, imageRoot);
        }
        return new S3AttachmentStorage(environment);
    }
}
