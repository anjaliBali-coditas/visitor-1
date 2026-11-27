package com.coditas.visitor.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import com.coditas.visitor.common.ApiException;
import com.coditas.visitor.user.Role;

/** Reads the logged-in user's id and role from the JWT of the current request. */
public final class CurrentUser {

    private CurrentUser() {}

    public static Long id() {
        return Long.valueOf(token().getToken().getSubject());
    }

    public static Role role() {
        return Role.valueOf(token().getToken().getClaimAsString(JwtService.ROLE_CLAIM));
    }

    public static boolean is(Role role) {
        return role() == role;
    }

    private static JwtAuthenticationToken token() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            return jwt;
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "Not authenticated");
    }
}
