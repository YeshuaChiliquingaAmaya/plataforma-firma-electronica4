// ruta: src/main/java/com/sectorpublico/firma/config/SecurityConfig.java
package com.sectorpublico.firma.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 1. Deshabilitar CSRF: Es una protección para navegadores.
                // Para una API REST pura como la nuestra, es seguro deshabilitarla.
                .csrf(csrf -> csrf.disable())

                // 2. Definir las reglas de autorización de peticiones
                .authorizeHttpRequests(auth -> auth
                        // 3. Permitir TODAS las peticiones que empiecen con "/api/"
                        .requestMatchers("/api/**").permitAll()
                        // 4. (Buena práctica) Cualquier otra petición debe estar autenticada
                        .anyRequest().authenticated());

        return http.build();
    }
}