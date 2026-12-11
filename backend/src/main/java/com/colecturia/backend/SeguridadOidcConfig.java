package com.colecturia.backend;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;

@Configuration
@Profile("oidc & !campus")
public class SeguridadOidcConfig {

    @Bean
    SecurityFilterChain seguridadApi(HttpSecurity http, RevocacionTokenService revocacionService) throws Exception {
        http
                .authorizeHttpRequests(reglas -> reglas
                        .requestMatchers(HttpMethod.GET, "/api/v1/public/qr/{qrUuid}").permitAll()
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));

        http.addFilterAfter(
                new RevocacionTokenFilter(revocacionService),
                BearerTokenAuthenticationFilter.class
        );
        return http.build();
    }
}
