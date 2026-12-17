package kr.ac.syu.hnv.domain.media.storage;

import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;

public interface ImageStorage {

    void put(String key, byte[] bytes, String contentType);

    void delete(String key);

    String url(String key);

    static CustomException unavailable() {
        return new CustomException(ErrorCode.STORAGE_UNAVAILABLE, "Image storage is unavailable.");
    }
}
