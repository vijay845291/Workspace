package com.trinet.hw.bss.datasetup.exception;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Every error leaves the API as RFC 7807 with type urn:bss-setup:error:{code} (TDD 8.5). */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final MultipartProperties uploads;

    /** A file over the limit is refused while the request is read, before any line is parsed (S4). */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ProblemDetail> uploadTooLarge(MaxUploadSizeExceededException ex) {
        return respond(ErrorCode.UPLOAD_REJECTED, problem(ErrorCode.UPLOAD_REJECTED,
                "The file is larger than " + uploads.getMaxFileSize().toMegabytes() + " MB"));
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemDetail> api(ApiException ex) {
        var pd = problem(ex.getCode(), ex.getMessage());
        ex.getExtensions().forEach(pd::setProperty);
        return respond(ex.getCode(), pd);
    }

    /*
     * Answered here rather than by the container's error page: the error dispatch does not carry the caller's
     * authentication, so it would turn these into 401.
     */

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ProblemDetail> noSuchPath(NoResourceFoundException ex) {
        return respond(ErrorCode.NOT_FOUND, problem(ErrorCode.NOT_FOUND, "No operation at /" + ex.getResourcePath()));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ProblemDetail> methodNotAllowed(HttpRequestMethodNotSupportedException ex) {
        var pd = problem(ErrorCode.METHOD_NOT_ALLOWED, ex.getMethod() + " is not allowed here");
        return ResponseEntity.status(ErrorCode.METHOD_NOT_ALLOWED.getStatus())
                .allow(ex.getSupportedHttpMethods() == null ? new HttpMethod[0] : ex.getSupportedHttpMethods().toArray(HttpMethod[]::new))
                .body(pd);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<ProblemDetail> missingParameter(MissingServletRequestParameterException ex) {
        return required(ex.getParameterName());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<ProblemDetail> missingPart(MissingServletRequestPartException ex) {
        return required(ex.getRequestPartName());
    }

    private static ResponseEntity<ProblemDetail> required(String name) {
        var pd = problem(ErrorCode.VALIDATION_FAILED, name + " is required");
        pd.setProperty("errors", Map.of(name, name + " is required"));
        return respond(ErrorCode.VALIDATION_FAILED, pd);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> invalid(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe -> errors.putIfAbsent(fe.getField(), fe.getDefaultMessage()));
        var pd = problem(ErrorCode.VALIDATION_FAILED, String.join("; ", errors.values()));
        pd.setProperty("errors", errors);
        return respond(ErrorCode.VALIDATION_FAILED, pd);
    }

    /** Constraint annotations on request parameters and path variables. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<ProblemDetail> invalidParameters(HandlerMethodValidationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors()
                .forEach(error -> errors.putIfAbsent(result.getMethodParameter().getParameterName(), error.getDefaultMessage())));
        var pd = problem(ErrorCode.VALIDATION_FAILED, String.join("; ", errors.values()));
        pd.setProperty("errors", errors);
        return respond(ErrorCode.VALIDATION_FAILED, pd);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ProblemDetail> unreadable(Exception ex) {
        return respond(ErrorCode.VALIDATION_FAILED,
                problem(ErrorCode.VALIDATION_FAILED, "Enter a valid date (yyyy-MM-dd) and valid values"));
    }

    @ExceptionHandler(AuthorizationDeniedException.class)
    ResponseEntity<ProblemDetail> denied(AuthorizationDeniedException ex) {
        return respond(ErrorCode.FORBIDDEN, problem(ErrorCode.FORBIDDEN, null));
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> stale(ObjectOptimisticLockingFailureException ex) {
        return respond(ErrorCode.STALE_UPDATE, problem(ErrorCode.STALE_UPDATE, null));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> integrity(DataIntegrityViolationException ex) {
        var cause = String.valueOf(ex.getMostSpecificCause().getMessage()).toLowerCase();
        var code = cause.contains("setup_request_open_uk") ? ErrorCode.SCOPE_ALREADY_OPEN : ErrorCode.DUPLICATE;
        log.info("Integrity violation mapped to {}: {}", code.getCode(), cause);
        return respond(code, problem(code, null));
    }

    private static ProblemDetail problem(ErrorCode code, String detail) {
        var pd = ProblemDetail.forStatusAndDetail(code.getStatus(), detail);
        pd.setType(URI.create(code.type()));
        pd.setTitle(code.getTitle());
        return pd;
    }

    private static ResponseEntity<ProblemDetail> respond(ErrorCode code, ProblemDetail pd) {
        return ResponseEntity.status(code.getStatus()).body(pd);
    }
}
