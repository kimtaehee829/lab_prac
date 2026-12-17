package kr.ac.syu.hnv.domain.media.service;

import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.ExifIFD0Directory;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Semaphore;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** 업로드 이미지를 검사하고 다시 인코딩한다. 위치 정보 같은 원본 메타데이터는 남지 않는다. */
@Component
public class ImageProcessor {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAX_SIDE = 8000;
    private static final long MAX_PIXELS = 25_000_000;
    private static final Map<String, String> CONTENT_TYPES =
            Map.of("jpeg", "image/jpeg", "png", "image/png", "webp", "image/webp");

    /** 큰 이미지 여러 장이 한꺼번에 메모리를 쓰지 않게 한 번에 하나만 처리한다. */
    private final Semaphore processing = new Semaphore(1);

    public record CleanImage(byte[] bytes, String extension, String contentType, int width, int height) {
    }

    public ImageProcessor() {
        ImageIO.scanForPlugins();
        if (!ImageIO.getImageReadersByFormatName("webp").hasNext()
                || !ImageIO.getImageWritersByFormatName("webp").hasNext()) {
            throw new IllegalStateException("WebP decoder and encoder are required.");
        }
    }

    public CleanImage process(MultipartFile file) {
        if (file.isEmpty()) {
            throw CustomException.invalid("Select a nonempty image.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new CustomException(ErrorCode.UPLOAD_TOO_LARGE, "The maximum image size is 5 MiB.");
        }
        if (!processing.tryAcquire()) {
            throw new CustomException(ErrorCode.IMAGE_PROCESSING_BUSY,
                    "Another image is being processed. Retry this upload shortly.");
        }
        try {
            return decodeAndClean(file.getBytes(), file.getContentType());
        } catch (CustomException e) {
            throw e;
        } catch (Exception e) {
            throw CustomException.invalid("The image could not be decoded.");
        } finally {
            processing.release();
        }
    }

    private CleanImage decodeAndClean(byte[] bytes, String declaredType) throws IOException {
        try (MemoryCacheImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw unsupported();
            }
            ImageReader reader = readers.next();
            try {
                String format = detectFormat(reader, declaredType);
                reader.setInput(input, true, true);
                requireAllowedSize(reader.getWidth(0), reader.getHeight(0));
                if (reader.getNumImages(false) > 1) {
                    throw CustomException.invalid("Animated images are not supported.");
                }
                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw unsupported();
                }
                return encode(orient(decoded, readOrientation(bytes)), format);
            } finally {
                reader.dispose();
            }
        }
    }

    private static String detectFormat(ImageReader reader, String declaredType) throws IOException {
        String format = reader.getFormatName().toLowerCase(Locale.ROOT);
        if (format.equals("jpg")) {
            format = "jpeg";
        }
        if (!CONTENT_TYPES.containsKey(format) || !CONTENT_TYPES.get(format).equals(declaredType)) {
            throw unsupported();
        }
        return format;
    }

    /** 디코딩하면 메모리를 크게 쓰므로 헤더의 크기만 보고 먼저 거부한다. */
    private static void requireAllowedSize(int width, int height) {
        if (width < 1 || height < 1 || width > MAX_SIDE || height > MAX_SIDE) {
            throw CustomException.invalid("Image dimensions must be between 1 and 8000 pixels.");
        }
        if ((long) width * height > MAX_PIXELS) {
            throw new CustomException(ErrorCode.IMAGE_PIXEL_LIMIT,
                    "Images must contain at most 25,000,000 pixels. Resize this image before uploading.");
        }
    }

    private static CleanImage encode(BufferedImage source, String format) throws IOException {
        boolean jpeg = format.equals("jpeg");
        BufferedImage clean = new BufferedImage(source.getWidth(), source.getHeight(),
                jpeg ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = clean.createGraphics();
        graphics.drawImage(source, 0, 0, null);
        graphics.dispose();
        source.flush();

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!ImageIO.write(clean, format, output)) {
            throw unsupported();
        }
        clean.flush();
        if (output.size() > MAX_BYTES) {
            throw new CustomException(ErrorCode.UPLOAD_TOO_LARGE, "The processed image exceeds 5 MiB. Use a smaller image.");
        }
        return new CleanImage(output.toByteArray(), jpeg ? "jpg" : format, CONTENT_TYPES.get(format),
                clean.getWidth(), clean.getHeight());
    }

    private static int readOrientation(byte[] bytes) {
        try {
            ExifIFD0Directory directory = ImageMetadataReader.readMetadata(new ByteArrayInputStream(bytes))
                    .getFirstDirectoryOfType(ExifIFD0Directory.class);
            return directory != null && directory.containsTag(ExifIFD0Directory.TAG_ORIENTATION)
                    ? directory.getInt(ExifIFD0Directory.TAG_ORIENTATION)
                    : 1;
        } catch (Exception e) {
            return 1;
        }
    }

    /** 메타데이터를 지우기 전에 EXIF 방향(2~8)을 실제 픽셀에 적용한다. */
    private static BufferedImage orient(BufferedImage input, int orientation) {
        if (orientation < 2 || orientation > 8) {
            return input;
        }
        int w = input.getWidth();
        int h = input.getHeight();
        AffineTransform transform = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            default -> new AffineTransform(0, -1, 1, 0, 0, w);
        };
        boolean rotated = orientation >= 5;
        BufferedImage output = new BufferedImage(rotated ? h : w, rotated ? w : h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = output.createGraphics();
        graphics.drawImage(input, transform, null);
        graphics.dispose();
        input.flush();
        return output;
    }

    private static CustomException unsupported() {
        return new CustomException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Only JPEG, PNG and WebP images are supported.");
    }
}
