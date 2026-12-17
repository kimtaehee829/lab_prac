package kr.ac.syu.hnv;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.concurrent.Semaphore;
import javax.imageio.*;
import javax.imageio.stream.MemoryCacheImageInputStream;
import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.exif.ExifIFD0Directory;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ImageProcessor {
    static final long MAX_PIXELS=25_000_000;
    private final Semaphore processing=new Semaphore(1);
    public record CleanImage(byte[] bytes,String extension,String contentType,int width,int height) {}
    public ImageProcessor() {
        ImageIO.scanForPlugins();
        if(!ImageIO.getImageReadersByFormatName("webp").hasNext() || !ImageIO.getImageWritersByFormatName("webp").hasNext())
            throw new IllegalStateException("WebP decoder and encoder are required.");
    }
    public CleanImage process(MultipartFile file) {
        if(file.isEmpty()) throw ApiProblem.invalid("Select a nonempty image.");
        if(file.getSize()>5L*1024*1024) throw new ApiProblem(413,"UPLOAD_TOO_LARGE","The maximum image size is 5 MiB.");
        if(!processing.tryAcquire()) throw new ApiProblem(503,"IMAGE_PROCESSING_BUSY","Another image is being processed. Retry this upload shortly.");
        Map<String,String> mime=Map.of("jpeg","image/jpeg","png","image/png","webp","image/webp");
        try {
            byte[] bytes=file.getBytes();
            try(var input=new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers=ImageIO.getImageReaders(input);
                if(!readers.hasNext()) throw unsupported();
                ImageReader reader=readers.next();
                try {
                    String format=reader.getFormatName().toLowerCase(Locale.ROOT);
                    if(format.equals("jpg")) format="jpeg";
                    if(!mime.containsKey(format)||!mime.get(format).equals(file.getContentType())) throw unsupported();
                    reader.setInput(input,true,true);
                    int w=reader.getWidth(0),h=reader.getHeight(0);
                    if(w<1||h<1||w>8000||h>8000) throw ApiProblem.invalid("Image dimensions must be between 1 and 8000 pixels.");
                    if((long)w*h>MAX_PIXELS) throw new ApiProblem(413,"IMAGE_PIXEL_LIMIT","Images must contain at most 25,000,000 pixels. Resize this image before uploading.");
                    if(reader.getNumImages(false)>1) throw ApiProblem.invalid("Animated images are not supported.");
                    BufferedImage decoded=reader.read(0);
                    if(decoded==null) throw unsupported();
                    decoded=orient(decoded,orientation(bytes));
                    // A fresh raster plus default writer parameters strips source metadata.
                    int type=format.equals("jpeg")?BufferedImage.TYPE_INT_RGB:BufferedImage.TYPE_INT_ARGB;
                    var clean=new BufferedImage(decoded.getWidth(),decoded.getHeight(),type);
                    Graphics2D graphics=clean.createGraphics(); graphics.drawImage(decoded,0,0,null); graphics.dispose(); decoded.flush();
                    var output=new ByteArrayOutputStream();
                    if(!ImageIO.write(clean,format,output)) throw unsupported();
                    int width=clean.getWidth(),height=clean.getHeight(); clean.flush();
                    if(output.size()>5L*1024*1024) throw new ApiProblem(413,"UPLOAD_TOO_LARGE","The processed image exceeds 5 MiB. Use a smaller image.");
                    return new CleanImage(output.toByteArray(),format.equals("jpeg")?"jpg":format,mime.get(format),width,height);
                } finally { reader.dispose(); }
            }
        } catch(ApiProblem e) { throw e; }
        catch(Exception e) { throw ApiProblem.invalid("The image could not be decoded."); }
        finally { processing.release(); }
    }
    int orientation(byte[] bytes) {
        try {
            var directory=ImageMetadataReader.readMetadata(new ByteArrayInputStream(bytes)).getFirstDirectoryOfType(ExifIFD0Directory.class);
            return directory!=null&&directory.containsTag(ExifIFD0Directory.TAG_ORIENTATION)?directory.getInt(ExifIFD0Directory.TAG_ORIENTATION):1;
        } catch(Exception e) { return 1; }
    }
    BufferedImage orient(BufferedImage input,int orientation) {
        if(orientation<2||orientation>8) return input;
        int w=input.getWidth(),h=input.getHeight();
        AffineTransform tx=switch(orientation) {
            case 2 -> new AffineTransform(-1,0,0,1,w,0);
            case 3 -> new AffineTransform(-1,0,0,-1,w,h);
            case 4 -> new AffineTransform(1,0,0,-1,0,h);
            case 5 -> new AffineTransform(0,1,1,0,0,0);
            case 6 -> new AffineTransform(0,1,-1,0,h,0);
            case 7 -> new AffineTransform(0,-1,-1,0,h,w);
            default -> new AffineTransform(0,-1,1,0,0,w);
        };
        var output=new BufferedImage(orientation>=5?h:w,orientation>=5?w:h,BufferedImage.TYPE_INT_ARGB);
        var graphics=output.createGraphics(); graphics.drawImage(input,tx,null); graphics.dispose(); input.flush(); return output;
    }
    ApiProblem unsupported() { return new ApiProblem(415,"UNSUPPORTED_MEDIA_TYPE","Only JPEG, PNG and WebP images are supported."); }
}
