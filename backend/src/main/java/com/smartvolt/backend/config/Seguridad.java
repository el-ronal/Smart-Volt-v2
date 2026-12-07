package com.smartvolt.backend.config;

import com.smartvolt.backend.security.FiltroTokenBearer;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;

@Configuration
public class Seguridad {

    @Bean
    SecurityFilterChain api(HttpSecurity http, FiltroTokenBearer tokens) throws Exception {
        return http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(Customizer.withDefaults())
                .addFilterBefore(tokens, BasicAuthenticationFilter.class)
                .authorizeHttpRequests(access -> access
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/sesion").hasAnyRole("ADMINISTRADOR", "SUPERVISOR", "OPERARIO")
                        .requestMatchers(HttpMethod.GET, "/api/directorio").hasAnyRole("ADMINISTRADOR", "SUPERVISOR", "OPERARIO")
                        .requestMatchers(HttpMethod.GET, "/api/usuarios", "/api/faenas").hasRole("ADMINISTRADOR")
                        .requestMatchers("/api/admin/**").hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET, "/api/marcaciones").hasRole("OPERARIO")
                        .requestMatchers(HttpMethod.POST, "/api/sesiones-envio").hasRole("OPERARIO")
                        .requestMatchers(HttpMethod.POST, "/api/marcaciones")
                            .hasAnyRole("OPERARIO", "ENVIO_MARCACIONES")
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    UserDetailsService usuarios(JdbcClient jdbc) {
        return id -> jdbc.sql("""
                SELECT contrasena_hash, rol, activo FROM usuarios WHERE id = :id AND archivado = FALSE
                """)
                .param("id", id)
                .query((row, number) -> User.withUsername(id)
                        .password(row.getString("contrasena_hash"))
                        .roles(row.getString("rol"))
                        .disabled(!row.getBoolean("activo"))
                        .build())
                .optional()
                .orElseThrow(() -> new UsernameNotFoundException("Usuario desconocido"));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
