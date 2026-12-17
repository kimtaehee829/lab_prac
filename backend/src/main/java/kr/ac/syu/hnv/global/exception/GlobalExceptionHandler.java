package kr.ac.syu.hnv.global.exception;

import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PessimisticLockException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;

import java.net.URI;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CustomException.class)
    public ResponseEntity<ProblemDetail> handleCustom(CustomException e) {
        return respond(e);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleInvalidBody(MethodArgumentNotValidException e) {
        List<FieldErrorResponse> fields = e.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldErrorResponse(error.getField(),
                        error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage()))
                .toList();
        return respond(new CustomException(ErrorCode.VALIDATION_FAILED, "Please check the supplied fields.", fields));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableJson(HttpMessageNotReadableException e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof UnrecognizedPropertyException) {
                return respond(ErrorCode.UNKNOWN_FIELD, "Unknown JSON field.");
            }
        }
        return respond(ErrorCode.VALIDATION_FAILED, "Invalid JSON or field value.");
    }

    @ExceptionHandler({ConstraintViolationException.class, HandlerMethodValidationException.class,
            MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class})
    public ResponseEntity<ProblemDetail> handleInvalidParameter(Exception e) {
        return respond(ErrorCode.VALIDATION_FAILED, "Invalid request parameter.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResource(NoResourceFoundException e) {
        return respond(CustomException.notFound());
    }

    @ExceptionHandler({OptimisticLockingFailureException.class, OptimisticLockException.class})
    public ResponseEntity<ProblemDetail> handleVersionConflict(Exception e) {
        return respond(ErrorCode.VERSION_CONFLICT, "This content has changed. Reload before saving.");
    }

    @ExceptionHandler({PessimisticLockingFailureException.class, PessimisticLockException.class, LockTimeoutException.class})
    public ResponseEntity<ProblemDetail> handleLockFailure(Exception e) {
        return respond(ErrorCode.WRITE_RETRY_REQUIRED,
                "The write was rolled back because another operation held a database lock. Retry the request.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethod(HttpRequestMethodNotSupportedException e) {
        return respond(new CustomException(ErrorCode.METHOD_NOT_ALLOWED,
                "This HTTP method is not supported for this resource."), e.getHeaders());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleContentType(HttpMediaTypeNotSupportedException e) {
        return respond(new CustomException(ErrorCode.UNSUPPORTED_MEDIA_TYPE,
                "The request Content-Type is not supported."), e.getHeaders());
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ProblemDetail> handleAccept(HttpMediaTypeNotAcceptableException e) {
        return respond(new CustomException(ErrorCode.NOT_ACCEPTABLE,
                "The requested response type is not supported."), e.getHeaders());
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ProblemDetail> handleMultipart(MultipartException e) {
        return respond(ErrorCode.INVALID_MULTIPART, "The multipart request could not be parsed.");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleUploadSize(MaxUploadSizeExceededException e) {
        return respond(ErrorCode.UPLOAD_TOO_LARGE, "The upload exceeds the permitted request size.");
    }

    /** 예외 문구, SQL, 접속 정보는 응답에 넣지 않는다. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception e) {
        return respond(ErrorCode.INTERNAL_ERROR, "The request could not be completed.");
    }

    private static ResponseEntity<ProblemDetail> respond(ErrorCode errorCode, String message) {
        return respond(new CustomException(errorCode, message));
    }

    private static ResponseEntity<ProblemDetail> respond(CustomException e) {
        return respond(e, HttpHeaders.EMPTY);
    }

    private static ResponseEntity<ProblemDetail> respond(CustomException e, HttpHeaders headers) {
        ErrorCode errorCode = e.getErrorCode();
        ResponseEntity.BodyBuilder response = ResponseEntity.status(errorCode.getStatus())
                .headers(headers)
                .cacheControl(CacheControl.noStore());
        if (errorCode.getRetryAfterSeconds() > 0) {
            response.header("Retry-After", String.valueOf(errorCode.getRetryAfterSeconds()));
        }
        return response.body(toProblem(e));
    }

    private static ProblemDetail toProblem(CustomException e) {
        ErrorCode errorCode = e.getErrorCode();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(errorCode.getStatus()), e.getMessage());
        problem.setType(URI.create("about:blank"));
        problem.setTitle(errorCode.name());
        problem.setProperty("code", errorCode.name());
        if (!e.getDetails().isEmpty()) {
            problem.setProperty(errorCode == ErrorCode.MEDIA_IN_USE ? "usages" : "fieldErrors", e.getDetails());
        }
        if (errorCode == ErrorCode.WRITE_RETRY_REQUIRED) {
            problem.setProperty("retryable", true);
        }
        return problem;
    }
}
