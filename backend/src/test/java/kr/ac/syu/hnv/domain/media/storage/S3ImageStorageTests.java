package kr.ac.syu.hnv.domain.media.storage;

import static org.assertj.core.api.Assertions.*;

import kr.ac.syu.hnv.global.config.StorageConfig;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class S3ImageStorageTests {

    @Test
    void productionStorageFailsClosedWithoutConfiguration() {
        assertThatThrownBy(() -> new StorageConfig(new MockEnvironment()).imageStorage())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not configured");
        assertThatThrownBy(() -> S3ImageStorage.requireHttps("http://storage.example.org"))
                .isInstanceOf(IllegalStateException.class);
    }
}
