package kr.ac.syu.hnv.global.common;

import kr.ac.syu.hnv.global.exception.CustomException;
import kr.ac.syu.hnv.global.exception.ErrorCode;

/** 요청에 담긴 version 검사. */
public final class Versions {

    private Versions() {
    }

    public static void require(long current, Long supplied) {
        if (supplied == null) {
            throw CustomException.invalid("version is required.");
        }
        if (supplied != current) {
            throw new CustomException(ErrorCode.VERSION_CONFLICT, "This content has changed. Reload before saving.");
        }
    }

    public static void requireAbsentOnCreate(Long supplied) {
        if (supplied != null) {
            throw CustomException.invalid("Do not supply version on create.");
        }
    }
}
