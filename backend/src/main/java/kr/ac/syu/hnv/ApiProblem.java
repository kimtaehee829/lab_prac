package kr.ac.syu.hnv;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PessimisticLockException;
import jakarta.persistence.LockTimeoutException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;

public class ApiProblem extends RuntimeException {
    public final int status;
    public final String code;
    public final List<?> fieldErrors;
    public ApiProblem(int status,String code,String message) { this(status,code,message,List.of()); }
    public ApiProblem(int status,String code,String message,List<?> errors) {
        super(message); this.status=status; this.code=code; this.fieldErrors=errors;
    }
    public ProblemDetail detail() {
        var p=ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(status),getMessage());
        p.setType(URI.create("about:blank")); p.setTitle(code); p.setProperty("code",code);
        if(!fieldErrors.isEmpty()) p.setProperty(code.equals("MEDIA_IN_USE")?"usages":"fieldErrors",fieldErrors);
        return p;
    }
    public static ApiProblem invalid(String message) { return new ApiProblem(400,"VALIDATION_FAILED",message); }
    public static ApiProblem missing() { return new ApiProblem(404,"NOT_FOUND","Content was not found."); }
    public static void write(HttpServletResponse response,int status,String code) throws IOException {
        response.setStatus(status); response.setContentType("application/problem+json");
        response.setHeader("Cache-Control","no-store");
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\""+code+"\",\"status\":"+status+",\"code\":\""+code+"\",\"detail\":\""+code+"\"}");
    }
}

@RestControllerAdvice
class ProblemAdvice {
    @ExceptionHandler(ApiProblem.class) ResponseEntity<ProblemDetail> problem(ApiProblem e) {
        var response=ResponseEntity.status(e.status).cacheControl(CacheControl.noStore());
        if(e.status==429) response.header("Retry-After","900");
        if(e.code.equals("WRITE_RETRY_REQUIRED")||e.code.equals("IMAGE_PROCESSING_BUSY")) response.header("Retry-After","1");
        return response.body(e.detail());
    }
    @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<ProblemDetail> invalid(MethodArgumentNotValidException e) {
        var fields=e.getBindingResult().getFieldErrors().stream().map(f->java.util.Map.of("field",f.getField(),"message",f.getDefaultMessage()==null?"Invalid value":f.getDefaultMessage())).toList();
        return problem(new ApiProblem(400,"VALIDATION_FAILED","Please check the supplied fields.",fields));
    }
    @ExceptionHandler(HttpMessageNotReadableException.class) ResponseEntity<ProblemDetail> json(HttpMessageNotReadableException e) {
        Throwable cause=e;
        while(cause!=null) { if(cause instanceof UnrecognizedPropertyException) return problem(new ApiProblem(400,"UNKNOWN_FIELD","Unknown JSON field.")); cause=cause.getCause(); }
        return problem(ApiProblem.invalid("Invalid JSON or field value."));
    }
    @ExceptionHandler({ConstraintViolationException.class,HandlerMethodValidationException.class,MethodArgumentTypeMismatchException.class,MissingServletRequestParameterException.class,MissingServletRequestPartException.class})
    ResponseEntity<ProblemDetail> invalidArgument(Exception e) { return problem(ApiProblem.invalid("Invalid request parameter.")); }
    @ExceptionHandler(NoResourceFoundException.class) ResponseEntity<ProblemDetail> notFound(Exception e) { return problem(ApiProblem.missing()); }
    @ExceptionHandler({OptimisticLockingFailureException.class,OptimisticLockException.class})
    ResponseEntity<ProblemDetail> conflict(Exception e) { return problem(new ApiProblem(409,"VERSION_CONFLICT","This content has changed. Reload before saving.")); }
    @ExceptionHandler({PessimisticLockingFailureException.class,PessimisticLockException.class,LockTimeoutException.class})
    ResponseEntity<ProblemDetail> locking(Exception e) {
        var p=new ApiProblem(503,"WRITE_RETRY_REQUIRED","The write was rolled back because another operation held a database lock. Retry the request.");
        var detail=p.detail(); detail.setProperty("retryable",true);
        return ResponseEntity.status(503).cacheControl(CacheControl.noStore()).header("Retry-After","1").body(detail);
    }
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ProblemDetail> method(HttpRequestMethodNotSupportedException e) {
        return ResponseEntity.status(405).headers(e.getHeaders()).cacheControl(CacheControl.noStore())
            .body(new ApiProblem(405,"METHOD_NOT_ALLOWED","This HTTP method is not supported for this resource.").detail());
    }
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ProblemDetail> mediaType(HttpMediaTypeNotSupportedException e) {
        return ResponseEntity.status(415).headers(e.getHeaders()).cacheControl(CacheControl.noStore())
            .body(new ApiProblem(415,"UNSUPPORTED_MEDIA_TYPE","The request Content-Type is not supported.").detail());
    }
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    ResponseEntity<ProblemDetail> accept(HttpMediaTypeNotAcceptableException e) {
        return ResponseEntity.status(406).headers(e.getHeaders()).cacheControl(CacheControl.noStore())
            .body(new ApiProblem(406,"NOT_ACCEPTABLE","The requested response type is not supported.").detail());
    }
    @ExceptionHandler(MultipartException.class) ResponseEntity<ProblemDetail> multipart(MultipartException e) {
        return problem(new ApiProblem(400,"INVALID_MULTIPART","The multipart request could not be parsed."));
    }
    @ExceptionHandler(MaxUploadSizeExceededException.class) ResponseEntity<ProblemDetail> upload(Exception e) {
        return problem(new ApiProblem(413,"UPLOAD_TOO_LARGE","The maximum image size is 5 MiB."));
    }
    @ExceptionHandler(Exception.class) ResponseEntity<ProblemDetail> unexpected(Exception e) {
        // Deliberately omit exception text, SQL, connection details and credentials.
        return problem(new ApiProblem(500,"INTERNAL_ERROR","The request could not be completed."));
    }
}
