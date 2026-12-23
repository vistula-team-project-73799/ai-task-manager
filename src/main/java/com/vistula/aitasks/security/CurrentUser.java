package com.vistula.aitasks.security;

import org.springframework.security.oauth2.jwt.Jwt;

// Reads the user id from a verified token (the "sub" claim)
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
