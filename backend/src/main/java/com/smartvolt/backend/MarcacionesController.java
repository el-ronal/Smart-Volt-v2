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
import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Tag(name = "Asistencia", description = "Registro idempotente e historial de entradas y salidas.")
class MarcacionesController {

    private static final String SELECCION_MARCACIONES = """
            SELECT uuid, usuario_id, faena_id, tipo, fecha_hora, jornada, metodo_registro, recibida_en
            FROM marcaciones
            """;
    private static final RowMapper<Marcacion> MAPEAR_MARCACION = (row, number) -> new Marcacion(
            row.getObject("uuid", UUID.class),
            row.getString("usuario_id"),
            row.getLong("faena_id"),
            Tipo.valueOf(row.getString("tipo")),
            row.getLong("fecha_hora"),
            row.getLong("jornada"),
            row.getString("metodo_registro"),
            row.getLong("recibida_en"));

    private final JdbcClient jdbc;

    MarcacionesController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping(path = "/api/marcaciones", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Consultar historial de asistencia", description = "Devuelve las marcaciones del operario autenticado.")
    @SecurityRequirement(name = "basicAuth")
    List<Marcacion> listar(Principal usuario) {
        return jdbc.sql(SELECCION_MARCACIONES + """
                WHERE usuario_id = :usuario
                ORDER BY fecha_hora DESC, recibida_en DESC, uuid
                """)
                .param("usuario", usuario.getName())
                .query(MAPEAR_MARCACION)
                .list();
    }

    @Transactional
    @PostMapping(path = "/api/marcaciones", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Registrar una marcación", description = "Acepta el mismo UUID como reintento seguro y rechaza otra marcación duplicada del mismo tipo y jornada.")
    @SecurityRequirements({@SecurityRequirement(name = "basicAuth"), @SecurityRequirement(name = "bearerAuth")})
    ResponseEntity<Marcacion> registrar(@Valid @RequestBody Solicitud solicitud, Principal usuario) {
        jdbc.sql("SELECT id FROM usuarios WHERE id = :id FOR UPDATE")
                .param("id", usuario.getName()).query(String.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));

        var existente = buscar(solicitud.uuid());
        if (existente != null) {
            return confirmarReintento(existente, solicitud, usuario.getName());
        }

        if (solicitud.tipo() == Tipo.ENTRADA && !solicitud.fechaHora().equals(solicitud.jornada())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "La entrada debe iniciar su jornada.");
        }
        if (solicitud.tipo() == Tipo.SALIDA) {
            boolean entradaExiste = jdbc.sql("""
                    SELECT COUNT(*) FROM marcaciones
                    WHERE usuario_id = :usuario AND jornada = :jornada
                      AND tipo = 'ENTRADA' AND faena_id = :faena
                    """).param("usuario", usuario.getName())
                    .param("jornada", solicitud.jornada()).param("faena", solicitud.faenaId())
                    .query(Long.class).single() == 1;
            if (!entradaExiste || solicitud.fechaHora() <= solicitud.jornada()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "La salida debe corresponder a una entrada previa de la misma jornada y faena.");
            }
        }
        boolean faenaAsignada = jdbc.sql("""
                SELECT COUNT(*) FROM asignaciones_faena
                WHERE usuario_id = :usuario AND faena_id = :faena
                  AND inicio <= :fecha AND (fin IS NULL OR fin > :fecha)
                """)
                .param("usuario", usuario.getName())
                .param("faena", solicitud.faenaId())
                .param("fecha", solicitud.jornada())
                .query(Long.class)
                .single() > 0;
        if (!faenaAsignada) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "La faena no corresponde a una asignación del operario para esta jornada.");
        }

        int insertadas = jdbc.sql("""
                INSERT INTO marcaciones
                    (uuid, usuario_id, faena_id, tipo, fecha_hora, jornada, metodo_registro, recibida_en)
                VALUES (:uuid, :usuario, :faena, :tipo, :hora, :jornada, :metodo, :recibida)
                ON CONFLICT DO NOTHING
                """)
                .param("uuid", solicitud.uuid())
                .param("usuario", usuario.getName())
                .param("faena", solicitud.faenaId())
                .param("tipo", solicitud.tipo().name())
                .param("hora", solicitud.fechaHora())
                .param("jornada", solicitud.jornada())
                .param("metodo", solicitud.metodoRegistro())
                .param("recibida", Instant.now().toEpochMilli())
                .update();

        Marcacion guardada = buscar(solicitud.uuid());
        if (insertadas == 1) return ResponseEntity.status(HttpStatus.CREATED).body(guardada);
        if (guardada != null) return confirmarReintento(guardada, solicitud, usuario.getName());
        throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Ya existe una marcación de este tipo en esa jornada.");
    }

    private ResponseEntity<Marcacion> confirmarReintento(Marcacion guardada, Solicitud solicitud, String usuarioId) {
        if (!guardada.usuarioId().equals(usuarioId)
                || guardada.faenaId() != solicitud.faenaId()
                || guardada.tipo() != solicitud.tipo()
                || guardada.fechaHora() != solicitud.fechaHora()
                || guardada.jornada() != solicitud.jornada()
                || !guardada.metodoRegistro().equals(solicitud.metodoRegistro())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El UUID ya corresponde a otra marcación.");
        }
        return ResponseEntity.ok(guardada);
    }

    private Marcacion buscar(UUID uuid) {
        return jdbc.sql(SELECCION_MARCACIONES + "WHERE uuid = :uuid")
                .param("uuid", uuid)
                .query(MAPEAR_MARCACION)
                .optional()
                .orElse(null);
    }

    enum Tipo { ENTRADA, SALIDA }

    record Solicitud(
            @NotNull UUID uuid,
            @NotNull @Positive Long faenaId,
            @NotNull Tipo tipo,
            @NotNull @Positive Long fechaHora,
            @NotNull @Positive Long jornada,
            @NotBlank @Size(max = 40) String metodoRegistro
    ) {}

    record Marcacion(
            UUID uuid, String usuarioId, long faenaId, Tipo tipo,
            long fechaHora, long jornada, String metodoRegistro, long recibidaEn
    ) {}
}
