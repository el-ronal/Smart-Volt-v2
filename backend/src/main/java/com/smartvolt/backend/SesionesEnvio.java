package com.smartvolt.backend;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.OncePerRequestFilter;

@RestController
@Tag(name = "Sesiones de sincronización", description = "Token de larga duración para enviar marcaciones pendientes.")
class SesionesEnvio {
    private static final long DURACION_MS = Duration.ofDays(30).toMillis();
    private static final Pattern TOKEN = Pattern.compile("Bearer ([a-f0-9]{64})");
    private final JdbcClient jdbc;
    private final SecureRandom random = new SecureRandom();

    SesionesEnvio(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @PostMapping("/api/sesiones-envio")
    @Operation(summary = "Crear token de envío", description = "Entrega un token para sincronizar marcaciones guardadas sin conexión.")
    @SecurityRequirement(name = "basicAuth")
    @Transactional
    ResponseEntity<Sesion> crear(Principal usuario) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new Sesion(emitir(usuario.getName(), "ENVIO")));
    }

    String emitir(String usuario, String alcance) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = HexFormat.of().formatHex(bytes);
        long ahora = System.currentTimeMillis();
        jdbc.sql("DELETE FROM sesiones_envio WHERE vence_en <= :ahora")
                .param("ahora", ahora)
                .update();
        jdbc.sql("""
                INSERT INTO sesiones_envio (token_hash, usuario_id, vence_en, alcance)
                VALUES (:hash, :usuario, :vence, :alcance)
                """)
                .param("hash", hash(token))
                .param("usuario", usuario)
                .param("vence", ahora + DURACION_MS)
                .param("alcance", alcance)
                .update();
        return token;
    }

    OncePerRequestFilter filtro() {
        return new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                    throws ServletException, IOException {
                String autorizacion = req.getHeader("Authorization");
                String ruta = req.getServletPath();
                boolean envio = "POST".equals(req.getMethod()) && "/api/marcaciones".equals(ruta);
                if (autorizacion != null && (envio || "/api/directorio".equals(ruta) || "/api/usuarios".equals(ruta)
                        || "/api/faenas".equals(ruta) || ruta.startsWith("/api/admin/"))) {
                    var credencial = TOKEN.matcher(autorizacion);
                    if (credencial.matches()) {
                        autenticar(credencial.group(1), envio);
                    }
                }
                chain.doFilter(req, res);
            }
        };
    }

    private void autenticar(String token, boolean envio) {
        jdbc.sql("""
                SELECT s.usuario_id, u.rol, s.alcance
                FROM sesiones_envio s JOIN usuarios u ON u.id = s.usuario_id
                WHERE s.token_hash = :hash AND s.vence_en > :ahora
                  AND u.activo = TRUE AND u.archivado = FALSE
                  AND (s.alcance = 'DIRECTORIO' OR (:envio = TRUE AND u.rol = 'OPERARIO'))
                """)
                .param("hash", hash(token))
                .param("ahora", System.currentTimeMillis())
                .param("envio", envio)
                .query((row, n) -> new Acceso(
                        row.getString("usuario_id"),
                        row.getString("alcance").equals("DIRECTORIO") ? row.getString("rol") : "ENVIO_MARCACIONES"))
                .optional()
                .ifPresent(acceso -> {
                    var auth = UsernamePasswordAuthenticationToken.authenticated(
                            acceso.usuario(), null, List.of(new SimpleGrantedAuthority("ROLE_" + acceso.rol())));
                    var contexto = SecurityContextHolder.createEmptyContext();
                    contexto.setAuthentication(auth);
                    SecurityContextHolder.setContext(contexto);
                });
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    record Sesion(String token) {}
    private record Acceso(String usuario, String rol) {}
}
