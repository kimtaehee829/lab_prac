package kr.ac.syu.hnv.global.config;

import kr.ac.syu.hnv.domain.media.storage.ImageStorage;
import kr.ac.syu.hnv.domain.media.storage.LocalImageStorage;
import kr.ac.syu.hnv.domain.media.storage.S3ImageStorage;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

@Configuration
@RequiredArgsConstructor
public class StorageConfig implements WebMvcConfigurer {

    private final Environment environment;

    /** 운영 프로필에서 외부 저장소 설정이 없으면 시작하지 않는다. */
    @Bean
    public ImageStorage imageStorage() {
        if (isLocal()) {
            return new LocalImageStorage(directory(),
                    environment.getProperty("hnv.storage.public-url", "http://localhost:8080/media"));
        }
        return new S3ImageStorage(environment);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if (isLocal()) {
            String location = Path.of(directory()).toAbsolutePath().normalize().toUri().toString();
            registry.addResourceHandler("/media/**")
                    .addResourceLocations(location.endsWith("/") ? location : location + "/")
                    .setCachePeriod(0);
        }
    }

    private String directory() {
        return environment.getProperty("hnv.storage.directory", "./var/media");
    }

    private boolean isLocal() {
        return environment.matchesProfiles("local", "test");
    }
}
