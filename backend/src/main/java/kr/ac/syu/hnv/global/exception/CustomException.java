package kr.ac.syu.hnv.global.exception;

import lombok.Getter;

import java.util.List;

@Getter
public class CustomException extends RuntimeException {

    private final ErrorCode errorCode;
    /** 필드 오류 또는 이미지 사용 위치. */
    private final transient List<?> details;

    public CustomException(ErrorCode errorCode, String message) {
        this(errorCode, message, List.of());
    }

    public CustomException(ErrorCode errorCode, String message, List<?> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details;
    }

    public static CustomException invalid(String message) {
        return new CustomException(ErrorCode.VALIDATION_FAILED, message);
    }

    public static CustomException invalidField(String field, String message) {
        return new CustomException(ErrorCode.VALIDATION_FAILED, message, List.of(new FieldErrorResponse(field, message)));
    }

    public static CustomException notFound() {
        return new CustomException(ErrorCode.NOT_FOUND, "Content was not found.");
    }
}
