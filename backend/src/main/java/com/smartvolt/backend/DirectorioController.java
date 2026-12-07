package com.smartvolt.backend;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Tag(name = "Directorio y administración", description = "Usuarios, faenas y asignaciones del sistema.")
class DirectorioController {
    private final JdbcClient jdbc;
    private final PasswordEncoder passwords;
    private final SesionesEnvio sesiones;

    DirectorioController(JdbcClient jdbc, PasswordEncoder passwords, SesionesEnvio sesiones) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.sesiones = sesiones;
    }

    @PostMapping("/api/sesion")
    @Operation(summary = "Iniciar sesión", description = "Usa autenticación Basic. Devuelve el directorio y un token Bearer.")
    @SecurityRequirement(name = "basicAuth")
    @Transactional
    ResponseEntity<InicioSesion> iniciarSesion(Principal principal) {
        var directorio = directorio(principal.getName());
        var token = sesiones.emitir(principal.getName(), "DIRECTORIO");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new InicioSesion(token, directorio));
    }

    @GetMapping("/api/directorio")
    @Operation(summary = "Consultar directorio", description = "Entrega los usuarios y faenas visibles para la cuenta autenticada.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    Directorio consultar(Principal principal) {
        return directorio(principal.getName());
    }

    @GetMapping("/api/usuarios")
    @Operation(summary = "Listar usuarios", description = "Disponible para administradores.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    List<UsuarioDirectorio> listarUsuarios(Principal principal) {
        exigirAdministrador(principal);
        return directorio(principal.getName()).usuarios();
    }

    @GetMapping("/api/faenas")
    @Operation(summary = "Listar faenas", description = "Disponible para administradores.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    List<FaenaDirectorio> listarFaenas(Principal principal) {
        exigirAdministrador(principal);
        return directorio(principal.getName()).faenas();
    }

    @PostMapping("/api/admin/usuarios")
    @Operation(summary = "Crear usuario")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional
    Directorio crearUsuario(@Valid @RequestBody UsuarioNuevo nuevo, Principal principal) {
        if (nuevo.clave().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalido("La contraseña supera el máximo de 72 bytes.");
        }
        var datos = nuevo.datos();
        comprobarSupervisor(nuevo.id(), datos);
        int creados = jdbc.sql("""
                INSERT INTO usuarios (id, contrasena_hash, nombre_completo, cargo, rol, supervisor_id)
                VALUES (:id, :hash, :nombre, :cargo, :rol, :supervisor)
                ON CONFLICT DO NOTHING
                """)
                .param("id", nuevo.id())
                .param("hash", passwords.encode(nuevo.clave()))
                .param("nombre", datos.nombreCompleto())
                .param("cargo", datos.cargo())
                .param("rol", datos.rol().name())
                .param("supervisor", datos.supervisorId())
                .update();
        if (creados == 0) throw conflicto("Ya existe un usuario con ese ID.");
        return directorio(principal.getName());
    }

    @PutMapping("/api/admin/usuarios/{id}")
    @Operation(summary = "Editar usuario")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional
    Directorio editarUsuario(@PathVariable String id, @Valid @RequestBody DatosUsuario datos, Principal principal) {
        var actual = bloquearUsuario(id);
        if (!actual.rol().equals(datos.rol().name())) {
            protegerCuentaAdministradora(id, principal);
            comprobarPersonal(id, false);
            if (actual.rol().equals("OPERARIO")) cerrarAsignacion(id, System.currentTimeMillis());
        }
        comprobarSupervisor(id, datos);
        jdbc.sql("""
                UPDATE usuarios SET nombre_completo = :nombre, cargo = :cargo, rol = :rol, supervisor_id = :supervisor
                WHERE id = :id
                """)
                .param("id", id)
                .param("nombre", datos.nombreCompleto())
                .param("cargo", datos.cargo())
                .param("rol", datos.rol().name())
                .param("supervisor", datos.supervisorId())
                .update();
        return directorio(principal.getName());
    }

    @PutMapping("/api/admin/usuarios/{id}/estado")
    @Operation(summary = "Activar o desactivar usuario")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional
    Directorio estadoUsuario(@PathVariable String id, @Valid @RequestBody Estado estado, Principal principal) {
        var actual = bloquearUsuario(id);
        if (!estado.activo()) {
            protegerCuentaAdministradora(id, principal);
            comprobarPersonal(id, true);
        } else if (actual.supervisorId() != null) {
            comprobarSupervisor(id, new DatosUsuario("", "", Rol.OPERARIO, actual.supervisorId()));
        }
        jdbc.sql("UPDATE usuarios SET activo = :activo WHERE id = :id")
                .param("id", id).param("activo", estado.activo()).update();
        return directorio(principal.getName());
    }

    @DeleteMapping("/api/admin/usuarios/{id}")
    @Operation(summary = "Archivar usuario", description = "Desactiva y conserva el historial relacionado.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional
    Directorio archivarUsuario(@PathVariable String id, Principal principal) {
        bloquearUsuario(id);
        protegerCuentaAdministradora(id, principal);
        comprobarPersonal(id, false);
        cerrarAsignacion(id, System.currentTimeMillis());
        jdbc.sql("UPDATE usuarios SET archivado = TRUE, activo = FALSE WHERE id = :id")
                .param("id", id).update();
        return directorio(principal.getName());
    }

    @PutMapping("/api/admin/usuarios/{id}/faena")
    @Operation(summary = "Asignar faena a operario")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional
    Directorio asignarFaena(@PathVariable String id, @RequestBody AsignarFaena datos, Principal principal) {
        var operario = bloquearUsuario(id);
        if (!operario.rol().equals("OPERARIO")) throw invalido("Solo se puede asignar una faena a un operario.");
        var vigente = jdbc.sql("""
                SELECT faena_id FROM asignaciones_faena WHERE usuario_id = :id AND fin IS NULL
                """).param("id", id).query(Long.class).optional().orElse(null);
        if (!java.util.Objects.equals(vigente, datos.faenaId())) {
            long ahora = System.currentTimeMillis();
            if (datos.faenaId() != null && !bloquearFaena(datos.faenaId())) {
                throw invalido("La faena debe estar activa.");
            }
            cerrarAsignacion(id, ahora);
            if (datos.faenaId() != null) {
                jdbc.sql("""
                        INSERT INTO asignaciones_faena (usuario_id, faena_id, inicio)
                        VALUES (:usuario, :faena, :inicio)
                        """).param("usuario", id).param("faena", datos.faenaId()).param("inicio", ahora).update();
            }
        }
        return directorio(principal.getName());
    }

    @PostMapping("/api/admin/faenas")
    @Operation(summary = "Crear faena")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional
    Directorio crearFaena(@Valid @RequestBody FaenaNueva nueva, Principal principal) {
        validarCoordenadas(nueva.datos());
        guardarFaena(jdbc.sql("""
                INSERT INTO faenas
                  (id, nombre, ubicacion, descripcion, fecha_inicio, fecha_termino, latitud, longitud, uuid_creacion)
                VALUES (nextval('faenas_seq'), :nombre, :ubicacion, :descripcion,
                        :inicio, :termino, :latitud, :longitud, :uuid)
                ON CONFLICT DO NOTHING
                """).param("uuid", nueva.uuid()), nueva.datos());
        return directorio(principal.getName());
    }

    @PutMapping("/api/admin/faenas/{id}")
    @Operation(summary = "Editar faena")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional
    Directorio editarFaena(@PathVariable long id, @Valid @RequestBody DatosFaena datos, Principal principal) {
        bloquearFaena(id);
        validarCoordenadas(datos);
        guardarFaena(jdbc.sql("""
                UPDATE faenas SET nombre = :nombre, ubicacion = :ubicacion, descripcion = :descripcion,
                    fecha_inicio = :inicio, fecha_termino = :termino, latitud = :latitud, longitud = :longitud
                WHERE id = :id
                """).param("id", id), datos);
        return directorio(principal.getName());
    }

    @DeleteMapping("/api/admin/faenas/{id}")
    @Operation(summary = "Archivar faena", description = "Desactiva la faena y conserva las asistencias históricas.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional
    Directorio archivarFaena(@PathVariable long id, Principal principal) {
        bloquearFaena(id);
        jdbc.sql("UPDATE faenas SET activa = FALSE WHERE id = :id").param("id", id).update();
        return directorio(principal.getName());
    }

    @PutMapping("/api/admin/faenas/{id}/estado")
    @Operation(summary = "Activar o desactivar faena")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    @Transactional
    Directorio estadoFaena(@PathVariable long id, @Valid @RequestBody Estado estado, Principal principal) {
        bloquearFaena(id);
        jdbc.sql("UPDATE faenas SET activa = :activa WHERE id = :id")
                .param("id", id).param("activa", estado.activo()).update();
        return directorio(principal.getName());
    }

    private void exigirAdministrador(Principal principal) {
        String rol = jdbc.sql("SELECT rol FROM usuarios WHERE id = :id AND activo = TRUE AND archivado = FALSE")
                .param("id", principal.getName()).query(String.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (!rol.equals("ADMINISTRADOR")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Se requiere rol administrador.");
        }
    }

    private Directorio directorio(String id) {
        String rol = jdbc.sql("SELECT rol FROM usuarios WHERE id = :id AND activo = TRUE AND archivado = FALSE")
                .param("id", id).query(String.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta no está activa."));
        var alcance = switch (Rol.valueOf(rol)) {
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
        var usuarios = usuariosSql.query((row, n) -> new UsuarioDirectorio(
                row.getString("id"), row.getString("nombre_completo"), row.getString("cargo"),
                row.getString("rol"), row.getBoolean("activo"), row.getBoolean("archivado"),
                row.getString("supervisor_id"), row.getObject("faena_id", Long.class),
                row.getObject("asignada_desde", Long.class))).list();
        var faenas = faenasSql.query((row, n) -> new FaenaDirectorio(
                row.getLong("id"), row.getString("nombre"), row.getString("ubicacion"),
                row.getString("descripcion"), row.getString("fecha_inicio"), row.getString("fecha_termino"),
                row.getBoolean("activa"), row.getObject("latitud", Double.class),
                row.getObject("longitud", Double.class))).list();
        return new Directorio(id, rol, usuarios, faenas);
    }

    private Cuenta bloquearUsuario(String id) {
        return jdbc.sql("""
                SELECT rol, activo, supervisor_id FROM usuarios WHERE id = :id AND archivado = FALSE FOR UPDATE
                """).param("id", id)
                .query((row, n) -> new Cuenta(row.getString("rol"), row.getBoolean("activo"), row.getString("supervisor_id")))
                .optional().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe el usuario."));
    }

    private boolean bloquearFaena(long id) {
        return jdbc.sql("SELECT activa FROM faenas WHERE id = :id FOR UPDATE")
                .param("id", id).query(Boolean.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe la faena."));
    }

    private void comprobarSupervisor(String id, DatosUsuario datos) {
        if (datos.supervisorId() == null) return;
        if (datos.rol() != Rol.OPERARIO || id.equals(datos.supervisorId())) {
            throw invalido("El supervisor debe ser distinto del operario.");
        }
        var supervisor = bloquearUsuario(datos.supervisorId());
        if (!supervisor.rol().equals("SUPERVISOR") || !supervisor.activo()) {
            throw invalido("El supervisor debe estar activo.");
        }
    }

    private void comprobarPersonal(String id, boolean soloActivos) {
        long total = jdbc.sql("""
                SELECT COUNT(*) FROM usuarios
                WHERE supervisor_id = :id AND rol = 'OPERARIO' AND archivado = FALSE
                """ + (soloActivos ? " AND activo = TRUE" : ""))
                .param("id", id).query(Long.class).single();
        if (total > 0) throw conflicto("Reasigna primero a los operarios de este supervisor.");
    }

    private void protegerCuentaAdministradora(String id, Principal principal) {
        if (id.equals(principal.getName())) throw conflicto("No puedes desactivar, archivar o cambiar el rol de tu cuenta.");
    }

    private void cerrarAsignacion(String id, long fecha) {
        jdbc.sql("UPDATE asignaciones_faena SET fin = :fecha WHERE usuario_id = :id AND fin IS NULL")
                .param("fecha", fecha).param("id", id).update();
    }

    private void validarCoordenadas(DatosFaena datos) {
        Double lat = datos.latitud();
        Double lon = datos.longitud();
        if (lat == null && lon == null) return;
        if (lat == null || lon == null || !Double.isFinite(lat) || !Double.isFinite(lon)
                || Math.abs(lat) > 90 || Math.abs(lon) > 180) {
            throw invalido("Ingresa coordenadas válidas para la faena.");
        }
    }

    private void guardarFaena(JdbcClient.StatementSpec sql, DatosFaena datos) {
        sql.param("nombre", datos.nombre()).param("ubicacion", datos.ubicacion())
                .param("descripcion", datos.descripcion()).param("inicio", datos.fechaInicio())
                .param("termino", datos.fechaTermino()).param("latitud", datos.latitud())
                .param("longitud", datos.longitud()).update();
    }

    private ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, mensaje);
    }

    private ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }

    enum Rol { ADMINISTRADOR, SUPERVISOR, OPERARIO }
    record UsuarioNuevo(@NotBlank @Size(max = 40) String id, @NotBlank @Size(min = 6, max = 72) String clave,
                        @NotNull @Valid DatosUsuario datos) {}
    record DatosUsuario(@NotBlank @Size(max = 150) String nombreCompleto,
                        @NotBlank @Size(max = 120) String cargo,
                        @NotNull Rol rol, @Size(max = 40) String supervisorId) {}
    record FaenaNueva(@NotNull UUID uuid, @NotNull @Valid DatosFaena datos) {}
    record DatosFaena(@NotBlank @Size(max = 120) String nombre, @NotBlank @Size(max = 180) String ubicacion,
                      @NotNull @Size(max = 2000) String descripcion,
                      @NotNull @Size(max = 30) String fechaInicio, @NotNull @Size(max = 30) String fechaTermino,
                      Double latitud, Double longitud) {}
    record Estado(@NotNull Boolean activo) {}
    record AsignarFaena(@Positive Long faenaId) {}
    record Cuenta(String rol, boolean activo, String supervisorId) {}
    record InicioSesion(String token, Directorio directorio) {}
    record Directorio(String usuarioId, String rol, List<UsuarioDirectorio> usuarios, List<FaenaDirectorio> faenas) {}
    record UsuarioDirectorio(String id, String nombreCompleto, String cargo, String rol, boolean activo,
                            boolean archivado, String supervisorId, Long faenaId, Long asignadaDesde) {}
    record FaenaDirectorio(long id, String nombre, String ubicacion, String descripcion, String fechaInicio,
                           String fechaTermino, boolean activa, Double latitud, Double longitud) {}
}

