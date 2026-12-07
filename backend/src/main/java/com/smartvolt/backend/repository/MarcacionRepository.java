package com.smartvolt.backend.repository;

import com.smartvolt.backend.dto.MarcacionDtos.Marcacion;
import com.smartvolt.backend.dto.MarcacionDtos.Tipo;
import com.smartvolt.backend.dto.MarcacionDtos.Solicitud;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Consultas JDBC de marcaciones e historial. */
@Repository
public class MarcacionRepository {
    private static final String SELECCION = """
            SELECT uuid, usuario_id, faena_id, tipo, fecha_hora, jornada, metodo_registro, recibida_en
            FROM marcaciones
            """;
    private static final RowMapper<Marcacion> MAPEAR = (row, number) -> new Marcacion(
            row.getObject("uuid", UUID.class), row.getString("usuario_id"), row.getLong("faena_id"),
            Tipo.valueOf(row.getString("tipo")), row.getLong("fecha_hora"), row.getLong("jornada"),
            row.getString("metodo_registro"), row.getLong("recibida_en"));

    private final JdbcClient jdbc;

    public MarcacionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean bloquearUsuario(String id) {
        return jdbc.sql("SELECT id FROM usuarios WHERE id = :id FOR UPDATE")
                .param("id", id).query(String.class).optional().isPresent();
    }

    public Marcacion buscar(UUID uuid) {
        return jdbc.sql(SELECCION + "WHERE uuid = :uuid").param("uuid", uuid)
                .query(MAPEAR).optional().orElse(null);
    }

    public boolean entradaExiste(String usuario, long jornada, long faena) {
        return jdbc.sql("""
                SELECT COUNT(*) FROM marcaciones
                WHERE usuario_id = :usuario AND jornada = :jornada
                  AND tipo = 'ENTRADA' AND faena_id = :faena
                """).param("usuario", usuario).param("jornada", jornada).param("faena", faena)
                .query(Long.class).single() == 1;
    }

    public boolean faenaAsignada(String usuario, long faena, long jornada) {
        return jdbc.sql("""
                SELECT COUNT(*) FROM asignaciones_faena
                WHERE usuario_id = :usuario AND faena_id = :faena
                  AND inicio <= :fecha AND (fin IS NULL OR fin > :fecha)
                """).param("usuario", usuario).param("faena", faena).param("fecha", jornada)
                .query(Long.class).single() > 0;
    }

    public int insertar(Solicitud solicitud, String usuario) {
        return jdbc.sql("""
                INSERT INTO marcaciones
                    (uuid, usuario_id, faena_id, tipo, fecha_hora, jornada, metodo_registro, recibida_en)
                VALUES (:uuid, :usuario, :faena, :tipo, :hora, :jornada, :metodo, :recibida)
                ON CONFLICT DO NOTHING
                """)
                .param("uuid", solicitud.uuid()).param("usuario", usuario).param("faena", solicitud.faenaId())
                .param("tipo", solicitud.tipo().name()).param("hora", solicitud.fechaHora())
                .param("jornada", solicitud.jornada()).param("metodo", solicitud.metodoRegistro())
                .param("recibida", System.currentTimeMillis()).update();
    }

    public List<Marcacion> listar(String usuario) {
        return jdbc.sql(SELECCION + """
                WHERE usuario_id = :usuario
                ORDER BY fecha_hora DESC, recibida_en DESC, uuid
                """).param("usuario", usuario).query(MAPEAR).list();
    }
}
