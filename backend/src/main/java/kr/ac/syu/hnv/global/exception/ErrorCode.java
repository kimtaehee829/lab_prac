package kr.ac.syu.hnv.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 응답의 code 값과 HTTP 상태. 이름은 프론트와 약속한 값이므로 바꾸지 않는다. */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    VALIDATION_FAILED(400),
    UNKNOWN_FIELD(400),
    INVALID_STATUS_TRANSITION(400),
    INVALID_MULTIPART(400),
    CURRENT_PASSWORD_INVALID(400),
    PASSWORD_POLICY_VIOLATION(400),

    UNAUTHENTICATED(401),
    LOGIN_FAILED(401),

    FORBIDDEN(403),
    CSRF_INVALID(403),
    PASSWORD_CHANGE_REQUIRED(403),

    NOT_FOUND(404),
    METHOD_NOT_ALLOWED(405),
    NOT_ACCEPTABLE(406),

    VERSION_CONFLICT(409),
    MEDIA_IN_USE(409),

    UPLOAD_TOO_LARGE(413),
    IMAGE_PIXEL_LIMIT(413),
    UNSUPPORTED_MEDIA_TYPE(415),

    RATE_LIMITED(429, 900),

    INTERNAL_ERROR(500),
    STORAGE_UNAVAILABLE(503),
    IMAGE_PROCESSING_BUSY(503, 1),
    WRITE_RETRY_REQUIRED(503, 1);

    private final int status;
    /** Retry-After 초. 0이면 헤더를 보내지 않는다. */
    private final int retryAfterSeconds;

    ErrorCode(int status) {
        this(status, 0);
    }
}
