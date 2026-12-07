package com.smartvolt.backend.repository;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Persistencia de tokens de sesión; solo se almacenan sus hashes. */
@Repository
public class SesionRepository {
    private final JdbcClient jdbc;

    public SesionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void eliminarVencidas(long ahora) {
        jdbc.sql("DELETE FROM sesiones_envio WHERE vence_en <= :ahora").param("ahora", ahora).update();
    }

    public void guardar(String hash, String usuario, long vence, String alcance) {
        jdbc.sql("""
                INSERT INTO sesiones_envio (token_hash, usuario_id, vence_en, alcance)
                VALUES (:hash, :usuario, :vence, :alcance)
                """).param("hash", hash).param("usuario", usuario)
                .param("vence", vence).param("alcance", alcance).update();
    }

    public Optional<Acceso> buscarAcceso(String hash, long ahora, boolean envio) {
        return jdbc.sql("""
                SELECT s.usuario_id, u.rol, s.alcance
                FROM sesiones_envio s JOIN usuarios u ON u.id = s.usuario_id
                WHERE s.token_hash = :hash AND s.vence_en > :ahora
                  AND u.activo = TRUE AND u.archivado = FALSE
                  AND (s.alcance = 'DIRECTORIO' OR (:envio = TRUE AND u.rol = 'OPERARIO'))
                """)
                .param("hash", hash).param("ahora", ahora).param("envio", envio)
                .query((row, n) -> new Acceso(row.getString("usuario_id"),
                        row.getString("alcance").equals("DIRECTORIO")
                                ? row.getString("rol") : "ENVIO_MARCACIONES"))
                .optional();
    }

    public record Acceso(String usuario, String rol) {}
}
