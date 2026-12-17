package kr.ac.syu.hnv;

import static org.assertj.core.api.Assertions.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockMultipartFile;

class BoundaryTests {
    @Test void productionStorageFailsClosedWithoutConfiguration() {
        assertThatThrownBy(()->new StorageConfig(new MockEnvironment()).storage()).isInstanceOf(IllegalStateException.class).hasMessageContaining("not configured");
        assertThatThrownBy(()->Storage.S3.checkHttps("http://storage.example.org")).isInstanceOf(IllegalStateException.class);
    }
    @Test void monthBoundaryUsesTheSeoulClock() {
        var clock=Clock.fixed(Instant.parse("2026-02-28T15:00:00Z"),ZoneId.of("Asia/Seoul"));
        var service=new ContentService(null,clock); service.month("2026-03");
        assertThatThrownBy(()->service.month("2026-04")).isInstanceOf(ApiProblem.class);
        assertThatThrownBy(()->service.month("2026-13")).isInstanceOf(ApiProblem.class);
    }
    @Test void imageHeaderDimensionsAndByteLimitAreEnforced() throws Exception {
        var processor=new ImageProcessor(); var out=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8001,1,BufferedImage.TYPE_INT_RGB),"png",out);
        assertThatThrownBy(()->processor.process(new MockMultipartFile("file","large.png","image/png",out.toByteArray()))).isInstanceOf(ApiProblem.class).hasMessageContaining("8000");
        assertThatThrownBy(()->processor.process(new MockMultipartFile("file","large.png","image/png",new byte[5*1024*1024+1]))).isInstanceOf(ApiProblem.class).extracting(e->((ApiProblem)e).status).isEqualTo(413);
    }
}
