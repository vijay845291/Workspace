package com.trinet.hw.bss.datasetup.security;

import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** Who is acting: the signed-in user, or SYSTEM for scheduler work. Used for audit columns and checks that depend on the request body. */
public record Actor(String id, String role) {

    public static final Actor SYSTEM = new Actor("SYSTEM", "SYSTEM");

    public static Actor current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getDetails() instanceof Role role)) {
            return SYSTEM;
        }
        return new Actor(auth.getName(), role.name());
    }

    public static boolean hasPermission(String permission) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(permission::equals);
    }

    /** For permissions that depend on the request body (workflow event, rule status), which an annotation cannot see. */
    public static void requirePermission(String permission) {
        if (!hasPermission(permission)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Your role does not hold " + permission);
        }
    }
}
