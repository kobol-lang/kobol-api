package org.kobol_lang.api.security;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Scope-based authorization checks over a {@link SecurityPrincipal}. */
public final class ScopeGuard {
    private ScopeGuard() {
    }

    /**
     * Requires every listed scope.
     *
     * @param principal the authenticated caller
     * @param required one or more scope names
     * @throws ApiSecurityException with {@code INSUFFICIENT_SCOPE}
     */
    public static void requireAll(SecurityPrincipal principal, String... required) {
        Guards.nonNull(principal, "Principal");
        List<String> missing = new ArrayList<String>();
        for (String scope : checkedScopes(required)) {
            if (!principal.hasScope(scope)) {
                missing.add(scope);
            }
        }
        if (!missing.isEmpty()) {
            throw insufficient(principal, "missing required scope(s): " + String.join(", ", missing));
        }
    }

    /**
     * Requires at least one listed scope.
     *
     * @param principal the authenticated caller
     * @param accepted one or more scope names
     * @throws ApiSecurityException with {@code INSUFFICIENT_SCOPE}
     */
    public static void requireAny(SecurityPrincipal principal, String... accepted) {
        Guards.nonNull(principal, "Principal");
        Guards.nonNull(accepted, "Scopes");
        if (accepted.length == 0) {
            throw new IllegalArgumentException("At least one scope is required");
        }
        boolean matched = false;
        for (String scope : accepted) {
            String required = Guards.text(scope, "Scope");
            matched |= principal.hasScope(required);
        }
        if (!matched) {
            throw insufficient(
                principal,
                "missing any accepted scope: " + String.join(", ", accepted)
            );
        }
    }

    private static List<String> checkedScopes(String[] scopes) {
        Guards.nonNull(scopes, "Scopes");
        if (scopes.length == 0) {
            throw new IllegalArgumentException("At least one scope is required");
        }
        List<String> values = new ArrayList<String>(scopes.length);
        Collections.addAll(values, scopes);
        for (String scope : values) {
            Guards.text(scope, "Scope");
        }
        return values;
    }

    private static ApiSecurityException insufficient(SecurityPrincipal principal, String detail) {
        return ApiSecurityException.of(
            ApiSecurityCodes.INSUFFICIENT_SCOPE,
            SecurityErrorCategory.AUTHORIZATION,
            "Principal '" + principal.subject() + "' is " + detail,
            "Request a token that carries the required scope"
        );
    }
}
