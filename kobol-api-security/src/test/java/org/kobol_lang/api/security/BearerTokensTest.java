package org.kobol_lang.api.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class BearerTokensTest {
    @Test
    void extractsTokenFromAuthorizationHeader() {
        assertEquals("abc.def.ghi", BearerTokens.extract("Bearer abc.def.ghi"));
        assertEquals("abc.def.ghi", BearerTokens.extract("bearer abc.def.ghi"));
        assertEquals("abc.def.ghi", BearerTokens.extract("  Bearer   abc.def.ghi  "));
    }

    @Test
    void formatsAuthorizationHeader() {
        assertEquals("Bearer abc.def.ghi", BearerTokens.header("abc.def.ghi"));
    }

    @Test
    void rejectsMissingHeader() {
        assertCode(ApiSecurityCodes.TOKEN_MISSING, null);
        assertCode(ApiSecurityCodes.TOKEN_MISSING, "   ");
    }

    @Test
    void rejectsMalformedHeader() {
        assertCode(ApiSecurityCodes.TOKEN_MALFORMED, "Bearer");
        assertCode(ApiSecurityCodes.TOKEN_MALFORMED, "Basic abc");
        assertCode(ApiSecurityCodes.TOKEN_MALFORMED, "Bearer ");
        assertCode(ApiSecurityCodes.TOKEN_MALFORMED, "Bearer a b");
    }

    private static void assertCode(String expected, String header) {
        ApiSecurityException failure = assertThrows(
            ApiSecurityException.class,
            () -> BearerTokens.extract(header)
        );
        assertEquals(expected, failure.getCode());
    }
}
