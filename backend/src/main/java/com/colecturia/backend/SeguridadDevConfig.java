package com.colecturia.backend;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@Profile("dev-local & !oidc & !campus")
public class SeguridadDevConfig {

    @Bean
    SecurityFilterChain seguridadDev(HttpSecurity http)
            throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(reglas -> reglas
                        .anyRequest().permitAll()
                );

        return http.build();
    }
}
