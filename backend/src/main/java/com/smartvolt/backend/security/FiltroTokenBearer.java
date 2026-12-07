package com.smartvolt.backend.security;

import com.smartvolt.backend.repository.SesionRepository.Acceso;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class FiltroTokenBearer extends OncePerRequestFilter {
    private static final Pattern TOKEN = Pattern.compile("Bearer ([a-f0-9]{64})");
    private final SesionesService sesiones;

    public FiltroTokenBearer(SesionesService sesiones) {
        this.sesiones = sesiones;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String autorizacion = request.getHeader("Authorization");
        String ruta = request.getServletPath();
        boolean envio = "POST".equals(request.getMethod()) && "/api/marcaciones".equals(ruta);
        boolean aceptaToken = envio || "/api/directorio".equals(ruta) || "/api/usuarios".equals(ruta)
                || "/api/faenas".equals(ruta) || ruta.startsWith("/api/admin/");
        if (autorizacion != null && aceptaToken) {
            var credencial = TOKEN.matcher(autorizacion);
            if (credencial.matches()) {
                sesiones.validar(credencial.group(1), envio).ifPresent(this::autenticar);
            }
        }
        chain.doFilter(request, response);
    }

    private void autenticar(Acceso acceso) {
        var autenticacion = UsernamePasswordAuthenticationToken.authenticated(
                acceso.usuario(), null, List.of(new SimpleGrantedAuthority("ROLE_" + acceso.rol())));
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacion);
        SecurityContextHolder.setContext(contexto);
    }
}
