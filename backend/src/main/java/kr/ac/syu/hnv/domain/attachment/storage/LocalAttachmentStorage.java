package kr.ac.syu.hnv.domain.attachment.storage;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import kr.ac.syu.hnv.domain.attachment.service.DocumentValidator;

/** Deliberately outside the /media resource-handler namespace. */
public class LocalAttachmentStorage implements AttachmentStorage {
    private final Path root;
    public LocalAttachmentStorage(Path root, Path publicImageRoot) {
        this.root = root.toAbsolutePath().normalize();
        if (this.root.startsWith(publicImageRoot.toAbsolutePath().normalize())) {
            throw new IllegalStateException("Attachment storage must be outside public image storage.");
        }
        try { Files.createDirectories(this.root); }
        catch (Exception e) { throw new IllegalStateException("Attachment storage is unavailable."); }
    }
    public void put(String key, byte[] bytes, String contentType) {
        AttachmentStorage.requireKey(key);
        try { Files.write(root.resolve(key), bytes, StandardOpenOption.CREATE_NEW); }
        catch (Exception e) { throw AttachmentStorage.unavailable(); }
    }
    public byte[] read(String key) {
        AttachmentStorage.requireKey(key);
        try (var input = Files.newInputStream(root.resolve(key))) {
            byte[] bytes = input.readNBytes(DocumentValidator.MAX_BYTES + 1);
            if (bytes.length > DocumentValidator.MAX_BYTES) throw AttachmentStorage.unavailable();
            return bytes;
        } catch (Exception e) { throw AttachmentStorage.unavailable(); }
    }
}
