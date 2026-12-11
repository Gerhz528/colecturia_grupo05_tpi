package com.colecturia.backend;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;

import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

@Configuration
@Profile("campus")
public class SeguridadCampusConfig {

    @Bean
    SecurityFilterChain seguridadCampus(
            HttpSecurity http,
            ClientRegistrationRepository registros,
            GrantedAuthoritiesMapper rolesCampus
    ) throws Exception {

        var resolver =
                new DefaultOAuth2AuthorizationRequestResolver(
                        registros,
                        "/oauth2/authorization"
                );

        resolver.setAuthorizationRequestCustomizer(
                OAuth2AuthorizationRequestCustomizers.withPkce()
        );

        http
                .authorizeHttpRequests(reglas -> reglas

                        .requestMatchers(
                                "/oauth2/authorization/campus",
                                "/login/oauth2/code/campus"
                        ).permitAll()

                        .requestMatchers(
                                "/api/v1/sesion/me",
                                "/api/v1/sesion/csrf"
                        )
                        .hasAnyRole(
                                "COLECTOR",
                                "COLECTOR_GENERAL",
                                "ESTUDIANTE",
                                "DOCENTE"
                        )

                        .anyRequest().denyAll()
                )

                .exceptionHandling(errores -> errores
                        .defaultAuthenticationEntryPointFor(
                                new HttpStatusEntryPoint(
                                        HttpStatus.UNAUTHORIZED
                                ),
                                PathPatternRequestMatcher
                                        .withDefaults()
                                        .matcher("/api/**")
                        )
                )

                .oauth2Login(login -> login

                        .authorizationEndpoint(endpoint -> endpoint
                                .authorizationRequestResolver(resolver)
                        )

                        .userInfoEndpoint(usuario -> usuario
                                .userAuthoritiesMapper(rolesCampus)
                        )

                        .defaultSuccessUrl(
                                "https://10.77.5.10:8090/",
                                true
                        )

                        .failureHandler((request, response, error) ->
                                response.setStatus(401)
                        )
                );

        http.logout(logout -> logout
                .logoutUrl("/api/v1/sesion/logout")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .logoutSuccessHandler(
                        new HttpStatusReturningLogoutSuccessHandler(
                                HttpStatus.NO_CONTENT
                        )
                )
        );

        return http.build();
    }

    @Bean
    GrantedAuthoritiesMapper rolesCampus(
            IdentidadCampusService identidadService
    ) {

        return autoridades -> {

            Set<GrantedAuthority> roles = new HashSet<>();

            for (GrantedAuthority autoridad : autoridades) {

                if (!(autoridad instanceof OidcUserAuthority oidc)) {
                    continue;
                }

                var token = oidc.getIdToken();

                String issuer = token.getIssuer().toString();
                String subject = token.getSubject();

                var identidad = identidadService
                        .consultarIdentidad(issuer, subject)
                        .orElseThrow(() ->
                                new OAuth2AuthenticationException(
                                        new OAuth2Error("access_denied")
                                )
                        );

                Object claim = token.getClaims().get("roles");

                if (!(claim instanceof List<?> rolesExternos)) {
                    continue;
                }

                for (Object valor : rolesExternos) {

                    if (!(valor instanceof String rol)) {
                        continue;
                    }

                    String rolInterno = switch (rol) {

                        case "G05_COLECTOR_GENERAL" ->
                                "COLECTOR_GENERAL";

                        case "G05_COLECTOR" ->
                                "COLECTOR";

                        case "ESTUDIANTE" ->
                                "ESTUDIANTE";

                        case "DOCENTE" ->
                                "DOCENTE";

                        default -> null;
                    };

                    if (rolInterno != null
                            && identidad.roles().contains(rolInterno)) {

                        roles.add(
                                new SimpleGrantedAuthority(
                                        "ROLE_" + rolInterno
                                )
                        );
                    }
                }
            }

            if (roles.isEmpty()) {

                throw new OAuth2AuthenticationException(
                        new OAuth2Error("access_denied")
                );
            }

            return roles;
        };
    }
}