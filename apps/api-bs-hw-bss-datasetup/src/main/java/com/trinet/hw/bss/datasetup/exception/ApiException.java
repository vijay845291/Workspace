package com.trinet.hw.bss.datasetup.exception;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;

/** Business error rendered as an RFC 7807 problem; extensions become problem properties. */
@Getter
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final Map<String, Object> extensions = new LinkedHashMap<>();

    public ApiException(ErrorCode code, String detail) {
        super(detail);
        this.code = code;
    }

    public ApiException with(String key, Object value) {
        extensions.put(key, value);
        return this;
    }

    public static ApiException notFound(String what) {
        return new ApiException(ErrorCode.NOT_FOUND, what + " not found");
    }

    public static ApiException field(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_FAILED, message).with("errors", Map.of(field, message));
    }
}
