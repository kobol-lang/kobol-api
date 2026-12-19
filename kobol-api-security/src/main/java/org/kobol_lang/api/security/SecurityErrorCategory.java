package org.kobol_lang.api.security;

/** The stage that produced an {@link ApiSecurityException}. */
public enum SecurityErrorCategory {
    /** The caller could not be authenticated. */
    AUTHENTICATION,
    /** The caller was authenticated but lacks a required permission. */
    AUTHORIZATION,
    /** The request or policy is invalid. */
    REQUEST,
    /** The security adapter is misconfigured. */
    CONFIGURATION
}
