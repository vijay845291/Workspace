package com.trinet.hw.bss.datasetup.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/** TDD 8.5 error catalogue. Problem type = urn:bss-setup:error:{code}. */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    VALIDATION_FAILED("validation-failed", HttpStatus.BAD_REQUEST, "Some fields are not valid"),
    REASON_REQUIRED("reason-required", HttpStatus.BAD_REQUEST, "A reason is required"),
    CARRIER_NOT_ALLOWED("carrier-not-allowed", HttpStatus.BAD_REQUEST, "This carrier is not mapped to the plan's BPL carrier"),
    UPLOAD_REJECTED("upload-rejected", HttpStatus.BAD_REQUEST, "The file cannot be processed"),
    FORBIDDEN("forbidden", HttpStatus.FORBIDDEN, "You do not have permission for this action"),
    APPROVER_IS_CREATOR("approver-is-creator", HttpStatus.FORBIDDEN, "The creator of a setup cannot approve it"),
    NOT_FOUND("not-found", HttpStatus.NOT_FOUND, "Not found"),
    METHOD_NOT_ALLOWED("method-not-allowed", HttpStatus.METHOD_NOT_ALLOWED, "This method is not allowed on this path"),
    WINDOW_NOT_OPEN("window-not-open", HttpStatus.CONFLICT, "The renewal window is not open"),
    SCOPE_ALREADY_OPEN("scope-already-open", HttpStatus.CONFLICT, "A setup already exists for this scope"),
    DUPLICATE("duplicate", HttpStatus.CONFLICT, "This record already exists"),
    CARRIER_IN_USE("carrier-in-use", HttpStatus.CONFLICT, "This carrier is in use and cannot be removed"),
    INVALID_TRANSITION("invalid-transition", HttpStatus.CONFLICT, "This action is not allowed in the current status"),
    PHASE_OUT_OF_ORDER("phase-out-of-order", HttpStatus.CONFLICT, "Complete the current phase first"),
    BPL_CHANGED("bpl-changed", HttpStatus.CONFLICT, "BPL data changed since the pull"),
    STALE_UPDATE("stale-update", HttpStatus.CONFLICT, "This record was changed by someone else — reload"),
    EXIT_CHECKS_FAILED("exit-checks-failed", HttpStatus.UNPROCESSABLE_ENTITY, "The phase cannot be completed"),
    EDITS_LOCKED("edits-locked", HttpStatus.LOCKED, "This setup is locked for review"),
    BPL_UNAVAILABLE("bpl-unavailable", HttpStatus.SERVICE_UNAVAILABLE, "BPL could not be read");

    private final String code;
    private final HttpStatus status;
    private final String title;

    public String type() {
        return "urn:bss-setup:error:" + code;
    }
}
