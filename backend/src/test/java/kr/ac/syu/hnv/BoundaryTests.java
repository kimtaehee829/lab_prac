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
    /** A tiny JPEG whose frame header claims 8000 x 8000, so only a pre-decode check can reject it cheaply. */
    static byte[] largeJpegHeader() throws Exception {
        var out=new ByteArrayOutputStream(); ImageIO.write(new BufferedImage(8,8,BufferedImage.TYPE_INT_RGB),"jpeg",out);
        byte[] bytes=out.toByteArray();
        for(int i=2;i<bytes.length-8;i++) if((bytes[i]&255)==0xFF&&(bytes[i+1]&255)==0xC0) {
            bytes[i+5]=bytes[i+7]=(byte)(8000>>8); bytes[i+6]=bytes[i+8]=(byte)8000; return bytes;
        }
        throw new IllegalStateException("JPEG frame header not found.");
    }
    @Test void commonPhonePhotoSizeIsAccepted() throws Exception {
        var out=new ByteArrayOutputStream(); ImageIO.write(new BufferedImage(4032,3024,BufferedImage.TYPE_INT_RGB),"jpeg",out);
        var image=new ImageProcessor().process(new MockMultipartFile("file","photo.jpg","image/jpeg",out.toByteArray()));
        assertThat(image.width()).isEqualTo(4032); assertThat(image.height()).isEqualTo(3024);
    }
    @Test void imageHeaderDimensionsAndByteLimitAreEnforced() throws Exception {
        var processor=new ImageProcessor(); var out=new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8001,1,BufferedImage.TYPE_INT_RGB),"png",out);
        assertThatThrownBy(()->processor.process(new MockMultipartFile("file","large.png","image/png",out.toByteArray()))).isInstanceOf(ApiProblem.class).hasMessageContaining("8000");
        assertThatThrownBy(()->processor.process(new MockMultipartFile("file","large.png","image/png",new byte[5*1024*1024+1]))).isInstanceOf(ApiProblem.class).extracting(e->((ApiProblem)e).status).isEqualTo(413);
    }
}
