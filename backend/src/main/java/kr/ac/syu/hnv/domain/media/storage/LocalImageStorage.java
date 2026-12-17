package kr.ac.syu.hnv.domain.media.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** 로컬 개발과 테스트 전용 저장소. */
public class LocalImageStorage implements ImageStorage {

    private final Path root;
    private final String publicUrl;

    public LocalImageStorage(String directory, String publicUrl) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
        this.publicUrl = publicUrl.replaceAll("/$", "");
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("Local storage directory is unavailable.");
        }
    }

    @Override
    public void put(String key, byte[] bytes, String contentType) {
        try {
            Files.write(resolve(key), bytes, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw ImageStorage.unavailable();
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw ImageStorage.unavailable();
        }
    }

    @Override
    public String url(String key) {
        return publicUrl + "/" + key;
    }

    private Path resolve(String key) {
        if (!key.matches("[a-f0-9-]{36}\\.(jpg|png|webp)")) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return root.resolve(key);
    }
}
