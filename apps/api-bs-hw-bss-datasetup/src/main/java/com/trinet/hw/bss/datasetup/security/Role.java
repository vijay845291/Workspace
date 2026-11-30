package com.trinet.hw.bss.datasetup.security;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** PRD section 4 / TDD 14.4. Permission keys to be confirmed with DCP AuthZ (OI-29). */
@Getter
@RequiredArgsConstructor
public enum Role {
    ADMIN(Set.of("bss-setup:window:write", "bss-setup:request:create", "bss-setup:phase:edit",
            "bss-setup:phase:complete", "bss-setup:request:admin", "bss-setup:read", "bss-setup:validation:run",
            "bss-setup:rule:write", "bss-setup:rule:approve")),
    CDM(Set.of("bss-setup:request:create", "bss-setup:phase:edit", "bss-setup:phase:complete",
            "bss-setup:request:approve", "bss-setup:read", "bss-setup:validation:run")),
    BUSINESS(Set.of("bss-setup:phase:edit", "bss-setup:phase:complete", "bss-setup:request:approve", "bss-setup:read",
            "bss-setup:validation:run")),
    VIEWER(Set.of("bss-setup:read")),
    SERVICE(Set.of("bss-setup:active-plans:read"));

    private final Set<String> permissions;

    /** The role named by a header value (case and surrounding spaces ignored), or empty when unknown. */
    public static Optional<Role> parse(String value) {
        var name = value.trim().toUpperCase();
        return Arrays.stream(values()).filter(r -> r.name().equals(name)).findFirst();
    }
}
