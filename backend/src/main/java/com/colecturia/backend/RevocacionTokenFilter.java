package com.colecturia.backend;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class RevocacionTokenFilter extends OncePerRequestFilter {

    private final RevocacionTokenService revocacionService;

    public RevocacionTokenFilter(
            RevocacionTokenService revocacionService) {

        this.revocacionService = revocacionService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        Authentication autenticacion =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (autenticacion instanceof JwtAuthenticationToken jwtAuth) {

            try {
                if (revocacionService.estaRevocado(jwtAuth.getToken())) {

                    SecurityContextHolder.clearContext();

                    response.setHeader(
                            "WWW-Authenticate",
                            "Bearer error=\"invalid_token\""
                    );

                    response.setStatus(401);
                    return;
                }

            } catch (DataAccessException e) {

                SecurityContextHolder.clearContext();
                response.setStatus(503);
                return;

            } catch (IllegalArgumentException e) {

                SecurityContextHolder.clearContext();

                response.setHeader(
                        "WWW-Authenticate",
                        "Bearer error=\"invalid_token\""
                );

                response.setStatus(401);
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
