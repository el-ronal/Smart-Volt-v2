package com.smartvolt.backend.repository;

import com.smartvolt.backend.dto.DirectorioDtos.Cuenta;
import com.smartvolt.backend.dto.DirectorioDtos.DatosFaena;
import com.smartvolt.backend.dto.DirectorioDtos.DatosUsuario;
import com.smartvolt.backend.dto.DirectorioDtos.Directorio;
import com.smartvolt.backend.dto.DirectorioDtos.FaenaDirectorio;
import com.smartvolt.backend.dto.DirectorioDtos.FaenaNueva;
import com.smartvolt.backend.dto.DirectorioDtos.Rol;
import com.smartvolt.backend.dto.DirectorioDtos.UsuarioDirectorio;
import com.smartvolt.backend.dto.DirectorioDtos.UsuarioNuevo;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Consultas JDBC del directorio, usuarios, faenas y asignaciones. */
@Repository
public class DirectorioRepository {
    private final JdbcClient jdbc;

    public DirectorioRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public int crearUsuario(UsuarioNuevo nuevo, DatosUsuario datos, String hash) {
        return jdbc.sql("""
                INSERT INTO usuarios (id, contrasena_hash, nombre_completo, cargo, rol, supervisor_id)
                VALUES (:id, :hash, :nombre, :cargo, :rol, :supervisor)
                ON CONFLICT DO NOTHING
                """)
                .param("id", nuevo.id()).param("hash", hash)
                .param("nombre", datos.nombreCompleto()).param("cargo", datos.cargo())
                .param("rol", datos.rol().name()).param("supervisor", datos.supervisorId())
                .update();
    }

    public void editarUsuario(String id, DatosUsuario datos) {
        jdbc.sql("""
                UPDATE usuarios SET nombre_completo = :nombre, cargo = :cargo,
                    rol = :rol, supervisor_id = :supervisor WHERE id = :id
                """)
                .param("id", id).param("nombre", datos.nombreCompleto())
                .param("cargo", datos.cargo()).param("rol", datos.rol().name())
                .param("supervisor", datos.supervisorId()).update();
    }

    public void estadoUsuario(String id, boolean activo) {
        jdbc.sql("UPDATE usuarios SET activo = :activo WHERE id = :id")
                .param("id", id).param("activo", activo).update();
    }

    public void archivarUsuario(String id) {
        jdbc.sql("UPDATE usuarios SET archivado = TRUE, activo = FALSE WHERE id = :id")
                .param("id", id).update();
    }

    public Long asignacionVigente(String id) {
        return jdbc.sql("SELECT faena_id FROM asignaciones_faena WHERE usuario_id = :id AND fin IS NULL")
                .param("id", id).query(Long.class).optional().orElse(null);
    }

    public void crearAsignacion(String usuario, long faena, long inicio) {
        jdbc.sql("""
                INSERT INTO asignaciones_faena (usuario_id, faena_id, inicio)
                VALUES (:usuario, :faena, :inicio)
                """).param("usuario", usuario).param("faena", faena).param("inicio", inicio).update();
    }

    public void cerrarAsignacion(String id, long fecha) {
        jdbc.sql("UPDATE asignaciones_faena SET fin = :fecha WHERE usuario_id = :id AND fin IS NULL")
                .param("fecha", fecha).param("id", id).update();
    }

    public void crearFaena(FaenaNueva nueva) {
        DatosFaena datos = nueva.datos();
        actualizarCamposFaena(jdbc.sql("""
                INSERT INTO faenas
                  (id, nombre, ubicacion, descripcion, fecha_inicio, fecha_termino, latitud, longitud, uuid_creacion)
                VALUES (nextval('faenas_seq'), :nombre, :ubicacion, :descripcion,
                        :inicio, :termino, :latitud, :longitud, :uuid)
                ON CONFLICT DO NOTHING
                """).param("uuid", nueva.uuid()), datos);
    }

    public void editarFaena(long id, DatosFaena datos) {
        actualizarCamposFaena(jdbc.sql("""
                UPDATE faenas SET nombre = :nombre, ubicacion = :ubicacion, descripcion = :descripcion,
                    fecha_inicio = :inicio, fecha_termino = :termino, latitud = :latitud, longitud = :longitud
                WHERE id = :id
                """).param("id", id), datos);
    }

    private void actualizarCamposFaena(JdbcClient.StatementSpec sql, DatosFaena datos) {
        sql.param("nombre", datos.nombre()).param("ubicacion", datos.ubicacion())
                .param("descripcion", datos.descripcion()).param("inicio", datos.fechaInicio())
                .param("termino", datos.fechaTermino()).param("latitud", datos.latitud())
                .param("longitud", datos.longitud()).update();
    }

    public void archivarFaena(long id) {
        jdbc.sql("UPDATE faenas SET activa = FALSE WHERE id = :id").param("id", id).update();
    }

    public void estadoFaena(long id, boolean activa) {
        jdbc.sql("UPDATE faenas SET activa = :activa WHERE id = :id")
                .param("id", id).param("activa", activa).update();
    }

    public String rolActivo(String id) {
        return jdbc.sql("SELECT rol FROM usuarios WHERE id = :id AND activo = TRUE AND archivado = FALSE")
                .param("id", id).query(String.class).optional().orElse(null);
    }

    public Cuenta bloquearUsuario(String id) {
        return jdbc.sql("""
                SELECT rol, activo, supervisor_id FROM usuarios WHERE id = :id AND archivado = FALSE FOR UPDATE
                """).param("id", id)
                .query((row, n) -> new Cuenta(row.getString("rol"), row.getBoolean("activo"),
                        row.getString("supervisor_id")))
                .optional().orElse(null);
    }

    public Boolean bloquearFaena(long id) {
        return jdbc.sql("SELECT activa FROM faenas WHERE id = :id FOR UPDATE")
                .param("id", id).query(Boolean.class).optional().orElse(null);
    }

    public long contarPersonal(String supervisorId, boolean soloActivos) {
        return jdbc.sql("""
                SELECT COUNT(*) FROM usuarios
                WHERE supervisor_id = :id AND rol = 'OPERARIO' AND archivado = FALSE
                """ + (soloActivos ? " AND activo = TRUE" : ""))
                .param("id", supervisorId).query(Long.class).single();
    }

    public Directorio construirDirectorio(String id) {
        String rol = rolActivo(id);
        if (rol == null) return null;
        String alcance = switch (Rol.valueOf(rol)) {
            case ADMINISTRADOR -> "TRUE";
            case SUPERVISOR -> "(u.id = :id OR u.supervisor_id = :id)";
            case OPERARIO -> "u.id = :id";
        };
        var usuariosSql = jdbc.sql("""
                SELECT u.id, u.nombre_completo, u.cargo, u.rol, u.activo, u.archivado, u.supervisor_id,
                       a.faena_id, a.inicio AS asignada_desde
                FROM usuarios u LEFT JOIN asignaciones_faena a ON a.usuario_id = u.id AND a.fin IS NULL
                WHERE
                """ + alcance + " ORDER BY u.id");
        var faenasSql = jdbc.sql("""
                SELECT f.id, f.nombre, f.ubicacion, f.descripcion, f.fecha_inicio, f.fecha_termino,
                       f.activa, f.latitud, f.longitud
                FROM faenas f
                """ + (rol.equals("ADMINISTRADOR") ? "" : """
                WHERE EXISTS (
                    SELECT 1 FROM asignaciones_faena a JOIN usuarios u ON u.id = a.usuario_id
                    WHERE a.faena_id = f.id AND
                """ + alcance + ")") + " ORDER BY f.id");
        if (!rol.equals("ADMINISTRADOR")) {
            usuariosSql.param("id", id);
            faenasSql.param("id", id);
        }
        List<UsuarioDirectorio> usuarios = usuariosSql.query((row, n) -> new UsuarioDirectorio(
                row.getString("id"), row.getString("nombre_completo"), row.getString("cargo"),
                row.getString("rol"), row.getBoolean("activo"), row.getBoolean("archivado"),
                row.getString("supervisor_id"), row.getObject("faena_id", Long.class),
                row.getObject("asignada_desde", Long.class))).list();
        List<FaenaDirectorio> faenas = faenasSql.query((row, n) -> new FaenaDirectorio(
                row.getLong("id"), row.getString("nombre"), row.getString("ubicacion"),
                row.getString("descripcion"), row.getString("fecha_inicio"), row.getString("fecha_termino"),
                row.getBoolean("activa"), row.getObject("latitud", Double.class),
                row.getObject("longitud", Double.class))).list();
        return new Directorio(id, rol, usuarios, faenas);
    }
}
