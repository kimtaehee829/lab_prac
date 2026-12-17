package kr.ac.syu.hnv.domain.media.service;

import static org.assertj.core.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

public class ImageProcessorTests {

    private final ImageProcessor processor = new ImageProcessor();

    @Test
    void commonPhonePhotoSizeIsAccepted() throws Exception {
        ImageProcessor.CleanImage image = processor.process(
                new MockMultipartFile("file", "photo.jpg", "image/jpeg", image(4032, 3024, "jpeg")));

        assertThat(image.width()).isEqualTo(4032);
        assertThat(image.height()).isEqualTo(3024);
    }

    @Test
    void imageHeaderDimensionsAndByteLimitAreEnforced() throws Exception {
        MockMultipartFile tooWide = new MockMultipartFile("file", "large.png", "image/png", image(8001, 1, "png"));
        assertThatThrownBy(() -> processor.process(tooWide))
                .isInstanceOf(CustomException.class)
                .hasMessageContaining("8000");

        MockMultipartFile tooHeavy = new MockMultipartFile("file", "large.png", "image/png", new byte[5 * 1024 * 1024 + 1]);
        assertThatThrownBy(() -> processor.process(tooHeavy))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UPLOAD_TOO_LARGE));
    }

    /** A tiny JPEG whose frame header claims 8000 x 8000, so only a pre-decode check can reject it cheaply. */
    public static byte[] largeJpegHeader() throws Exception {
        byte[] bytes = image(8, 8, "jpeg");
        for (int i = 2; i < bytes.length - 8; i++) {
            if ((bytes[i] & 255) == 0xFF && (bytes[i + 1] & 255) == 0xC0) {
                bytes[i + 5] = bytes[i + 7] = (byte) (8000 >> 8);
                bytes[i + 6] = bytes[i + 8] = (byte) 8000;
                return bytes;
            }
        }
        throw new IllegalStateException("JPEG frame header not found.");
    }

    private static byte[] image(int width, int height, String format) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, out);
        return out.toByteArray();
    }
}
