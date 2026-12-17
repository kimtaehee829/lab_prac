package kr.ac.syu.hnv.domain.attachment.storage;

import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;

public interface AttachmentStorage {
    void put(String key, byte[] bytes, String contentType);
    byte[] read(String key);
    static CustomException unavailable() {
        return new CustomException(ErrorCode.STORAGE_UNAVAILABLE, "Document storage is unavailable.");
    }
    static void requireKey(String key) {
        if (!key.matches("[a-f0-9-]{36}\\.[a-z0-9]{1,5}")) throw unavailable();
    }
}
