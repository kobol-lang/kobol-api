package org.kobol_lang.api.security;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Immutable identity produced by an authentication adapter.
 *
 * <p>The subject is the stable identity of the caller. The issuer, audience,
 * scopes, and claims add context. The claims map is a shallow, unmodifiable copy
 * of the adapter output; nested collections are not copied again, so treat them
 * as read-only.
 */
public final class SecurityPrincipal {
    private final AuthenticationMethod method;
    private final String subject;
    private final String issuer;
    private final List<String> audience;
    private final Set<String> scopes;
    private final Instant issuedAt;
    private final Instant expiresAt;
    private final Map<String, Object> claims;

    private SecurityPrincipal(Builder builder) {
        this.method = builder.method;
        this.subject = builder.subject;
        this.issuer = builder.issuer;
        this.audience = Collections.unmodifiableList(new ArrayList<String>(builder.audience));
        this.scopes = Collections.unmodifiableSet(new LinkedHashSet<String>(builder.scopes));
        this.issuedAt = builder.issuedAt;
        this.expiresAt = builder.expiresAt;
        this.claims = Collections.unmodifiableMap(new LinkedHashMap<String, Object>(builder.claims));
    }

    /** Starts a principal for the given authentication method. */
    public static Builder builder(AuthenticationMethod method) {
        return new Builder(method);
    }

    public AuthenticationMethod method() {
        return method;
    }

    public String subject() {
        return subject;
    }

    /** The issuer, or {@code null} when the adapter has none. */
    public String issuer() {
        return issuer;
    }

    public List<String> audience() {
        return audience;
    }

    public Set<String> scopes() {
        return scopes;
    }

    /** The issue time, or {@code null} when the adapter has none. */
    public Instant issuedAt() {
        return issuedAt;
    }

    /** The expiry time, or {@code null} when the adapter has none. */
    public Instant expiresAt() {
        return expiresAt;
    }

    public Map<String, Object> claims() {
        return claims;
    }

    /** Returns the raw claim value, or {@code null} when absent. */
    public Object claim(String name) {
        return claims.get(Guards.text(name, "Claim name"));
    }

    /** Returns the claim value when it is a string, otherwise {@code null}. */
    public String claimAsString(String name) {
        Object value = claim(name);
        return value instanceof String ? (String) value : null;
    }

    public boolean hasScope(String scope) {
        return scopes.contains(Guards.text(scope, "Scope"));
    }

    public boolean hasAnyScope(String... candidates) {
        Guards.nonNull(candidates, "Candidate scopes");
        for (String candidate : candidates) {
            if (hasScope(candidate)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasAllScopes(String... required) {
        Guards.nonNull(required, "Required scopes");
        for (String scope : required) {
            if (!hasScope(scope)) {
                return false;
            }
        }
        return true;
    }

    /** Mutable builder; {@link #build()} validates the complete principal. */
    public static final class Builder {
        private final AuthenticationMethod method;
        private final List<String> audience = new ArrayList<String>();
        private final Set<String> scopes = new LinkedHashSet<String>();
        private final Map<String, Object> claims = new LinkedHashMap<String, Object>();
        private String subject;
        private String issuer;
        private Instant issuedAt;
        private Instant expiresAt;

        private Builder(AuthenticationMethod method) {
            this.method = Guards.nonNull(method, "Authentication method");
        }

        public Builder subject(String value) {
            this.subject = value;
            return this;
        }

        public Builder issuer(String value) {
            this.issuer = value;
            return this;
        }

        public Builder audience(Collection<String> values) {
            this.audience.clear();
            if (values != null) {
                for (String value : values) {
                    this.audience.add(Guards.text(value, "Audience value"));
                }
            }
            return this;
        }

        public Builder scopes(Collection<String> values) {
            this.scopes.clear();
            if (values != null) {
                for (String value : values) {
                    this.scopes.add(Guards.text(value, "Scope value"));
                }
            }
            return this;
        }

        public Builder issuedAt(Instant value) {
            this.issuedAt = value;
            return this;
        }

        public Builder expiresAt(Instant value) {
            this.expiresAt = value;
            return this;
        }

        public Builder claims(Map<String, ?> values) {
            this.claims.clear();
            if (values != null) {
                for (Map.Entry<String, ?> entry : values.entrySet()) {
                    this.claims.put(Guards.text(entry.getKey(), "Claim name"), entry.getValue());
                }
            }
            return this;
        }

        public SecurityPrincipal build() {
            Guards.text(subject, "Subject");
            if (issuer != null) {
                Guards.text(issuer, "Issuer");
            }
            if (issuedAt != null && expiresAt != null && !expiresAt.isAfter(issuedAt)) {
                throw new IllegalArgumentException("Expiry must be after the issue time");
            }
            return new SecurityPrincipal(this);
        }
    }
}
