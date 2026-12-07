
package com.example.smartvolt.datos.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.smartvolt.modelo.Asistencia
import com.example.smartvolt.modelo.AsignacionFaena
import com.example.smartvolt.modelo.IncidenciaAsistencia
import com.example.smartvolt.util.FechaHoraUtils
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Dao
interface AsistenciaDAO {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun registrarAsistencia(asistencia: Asistencia): Long

    @Query("""
        SELECT * FROM asistencias
        WHERE usuarioId = :usuarioId
        ORDER BY fechaHora DESC, id DESC
    """)
    fun listarAsistenciasPorUsuario(
        usuarioId: String
    ): Flow<List<Asistencia>>

    @Query("SELECT DISTINCT usuarioId FROM asistencias WHERE estadoSincronizacion = 'PENDIENTE'")
    suspend fun usuariosConMarcacionesPendientes(): List<String>

    @Query("""
        SELECT m.id, m.uuid, m.tipo, m.fechaHora, m.jornada, m.metodoRegistro, a.faenaId
        FROM asistencias m LEFT JOIN asignaciones_faena a ON a.id = m.asignacionId
        WHERE m.usuarioId = :usuario AND m.estadoSincronizacion = 'PENDIENTE'
        ORDER BY m.fechaHora, m.id
        LIMIT 50
    """)
    suspend fun marcacionesPendientes(usuario: String): List<MarcacionPendiente>

    @Query("""
        UPDATE asistencias SET estadoSincronizacion = :estado
        WHERE id = :id AND estadoSincronizacion = 'PENDIENTE'
    """)
    suspend fun actualizarResultadoEnvio(id: Long, estado: String)

    @Query("""
        UPDATE asistencias SET estadoSincronizacion = 'PENDIENTE'
        WHERE usuarioId = :usuarioId AND estadoSincronizacion = 'REVISAR_FAENA'
    """)
    suspend fun prepararReintentoFaenas(usuarioId: String): Int

    @Query("""
        SELECT * FROM asistencias
        WHERE usuarioId = :usuarioId
        ORDER BY fechaHora DESC, id DESC
        LIMIT 1
    """)
    suspend fun obtenerUltimaAsistencia(
        usuarioId: String
    ): Asistencia?

    @Query("""
        SELECT asistencias.*
        FROM asistencias
        INNER JOIN usuarios
            ON asistencias.usuarioId = usuarios.id
        WHERE usuarios.supervisorId = :supervisorId
          AND usuarios.rol = 'OPERARIO'
        ORDER BY asistencias.fechaHora DESC, asistencias.id DESC
    """)
    fun listarAsistenciasPorSupervisor(
        supervisorId: String
    ): Flow<List<Asistencia>>

    @Query("""
        SELECT a.* FROM asignaciones_faena a
        JOIN faenas f ON a.faenaId = f.id
        JOIN usuarios u ON a.usuarioId = u.id
        WHERE a.usuarioId = :usuarioId AND a.fin IS NULL
          AND f.activa = 1 AND u.activo = 1 AND u.rol = 'OPERARIO'
        LIMIT 1
    """)
    suspend fun obtenerAsignacionActiva(usuarioId: String): AsignacionFaena?

    @Query("SELECT * FROM asignaciones_faena WHERE usuarioId = :usuarioId")
    fun listarAsignaciones(usuarioId: String): Flow<List<AsignacionFaena>>

    @Query("SELECT * FROM incidencias_asistencia WHERE usuarioId = :usuarioId ORDER BY id DESC")
    fun listarIncidencias(usuarioId: String): Flow<List<IncidenciaAsistencia>>

    @Query("""
        SELECT i.* FROM incidencias_asistencia i
        JOIN usuarios u ON u.id = i.usuarioId
        JOIN usuarios s ON s.id = u.supervisorId
        WHERE s.id = :supervisorId AND s.activo = 1 AND s.rol = 'SUPERVISOR'
          AND u.rol = 'OPERARIO'
        ORDER BY CASE WHEN i.estado = 'PENDIENTE' THEN 0 ELSE 1 END, i.id DESC
    """)
    fun listarIncidenciasEquipo(supervisorId: String): Flow<List<IncidenciaAsistencia>>

    @Query("SELECT * FROM asistencias WHERE usuarioId = :usuarioId ORDER BY fechaHora, id")
    suspend fun obtenerHistorial(usuarioId: String): List<Asistencia>

    @Query("SELECT * FROM incidencias_asistencia WHERE usuarioId = :usuarioId")
    suspend fun obtenerIncidencias(usuarioId: String): List<IncidenciaAsistencia>

    @Query("""
        SELECT a.* FROM asignaciones_faena a WHERE usuarioId = :usuarioId
        AND inicio <= :fecha AND (fin IS NULL OR fin > :fecha)
        ORDER BY inicio DESC LIMIT 1
    """)
    suspend fun obtenerAsignacionEn(usuarioId: String, fecha: Long): AsignacionFaena?

    @Query("SELECT EXISTS(SELECT 1 FROM usuarios WHERE id = :usuarioId AND activo = 1 AND rol = 'OPERARIO')")
    suspend fun esOperarioActivo(usuarioId: String): Boolean

    @Insert
    suspend fun insertarIncidencia(incidencia: IncidenciaAsistencia)

    @androidx.room.Update
    suspend fun actualizarIncidencia(incidencia: IncidenciaAsistencia)

    @Query("""
        SELECT i.* FROM incidencias_asistencia i
        JOIN usuarios u ON u.id = i.usuarioId
        JOIN usuarios s ON s.id = u.supervisorId
        WHERE i.id = :id AND i.estado = 'PENDIENTE' AND u.rol = 'OPERARIO'
          AND s.id = :supervisorId AND s.rol = 'SUPERVISOR' AND s.activo = 1
    """)
    suspend fun obtenerIncidenciaPendiente(id: Long, supervisorId: String): IncidenciaAsistencia?

    @Transaction
    suspend fun solicitarIncidencia(
        usuarioId: String,
        jornada: Long,
        tipo: String,
        hora: Long,
        motivo: String
    ) {
        check(esOperarioActivo(usuarioId)) { "La cuenta del operario debe estar activa." }
        check(tipo == "ENTRADA" || tipo == "SALIDA")
        check(motivo.isNotBlank()) { "Indica el motivo de la solicitud." }
        val historial = FechaHoraUtils.agruparJornadas(obtenerHistorial(usuarioId))
        val marcas = historial[jornada].orEmpty()
        check(marcas.isNotEmpty() || FechaHoraUtils.inicioDia(jornada) == jornada) {
            "Selecciona una jornada válida."
        }
        val marcacion = marcas.firstOrNull { it.tipo == tipo }
        val incidencias = obtenerIncidencias(usuarioId)
        check(incidencias.none {
            it.jornada == jornada && it.tipo == tipo && it.estado == "PENDIENTE"
        }) { "Ya existe una solicitud pendiente para esta marcación." }
        validarHora(jornada, tipo, hora, marcas, incidencias)
        val asignacionId = if (marcas.isNotEmpty()) {
            marcas.firstNotNullOfOrNull { it.asignacionId }
        } else {
            obtenerAsignacionEn(usuarioId, hora)?.id
        }
        insertarIncidencia(IncidenciaAsistencia(
            usuarioId = usuarioId, asignacionId = asignacionId, marcacionId = marcacion?.id,
            jornada = jornada, tipo = tipo, horaPropuesta = hora, motivo = motivo.trim()
        ))
    }

    @Transaction
    suspend fun resolverIncidencia(id: Long, supervisorId: String, aceptar: Boolean, motivo: String) {
        val incidencia = checkNotNull(obtenerIncidenciaPendiente(id, supervisorId)) {
            "La solicitud ya fue resuelta o no pertenece a tu equipo."
        }
        val ahora = System.currentTimeMillis()
        var marcacionId = incidencia.marcacionId
        if (aceptar) {
            val marcas = FechaHoraUtils.agruparJornadas(obtenerHistorial(incidencia.usuarioId))
                .get(incidencia.jornada).orEmpty()
            val marca = marcas.firstOrNull { it.tipo == incidencia.tipo }
            check(marca?.id == marcacionId) {
                "La marcación cambió. Rechaza esta solicitud para que el operario pueda enviar otra."
            }
            validarHora(incidencia.jornada, incidencia.tipo, incidencia.horaPropuesta,
                marcas, obtenerIncidencias(incidencia.usuarioId))
            if (marcacionId == null) {
                marcacionId = registrarAsistencia(Asistencia(
                    usuarioId = incidencia.usuarioId,
                    fechaHora = incidencia.horaPropuesta,
                    tipo = incidencia.tipo,
                    metodoRegistro = "JUSTIFICACION",
                    asignacionId = marcas.firstNotNullOfOrNull { it.asignacionId } ?: incidencia.asignacionId,
                    uuid = UUID.randomUUID().toString(),
                    jornada = incidencia.jornada,
                    estadoSincronizacion = "PENDIENTE"
                ))
            }
        } else {
            check(motivo.isNotBlank()) { "Indica el motivo del rechazo." }
        }
        actualizarIncidencia(incidencia.copy(
            marcacionId = marcacionId, estado = if (aceptar) "ACEPTADA" else "RECHAZADA",
            supervisorId = supervisorId, fechaRevision = ahora,
            motivoRechazo = motivo.trim().takeUnless { aceptar }
        ))
    }

    private fun validarHora(
        jornada: Long, tipo: String, hora: Long, marcas: List<Asistencia>,
        incidencias: List<IncidenciaAsistencia>
    ) {
        val inicio = FechaHoraUtils.inicioDia(jornada)
        val fin = FechaHoraUtils.sumarDias(inicio, if (tipo == "SALIDA") 2 else 1)
        check(hora in inicio until fin && hora <= System.currentTimeMillis()) {
            "La hora debe corresponder a la jornada y no puede estar en el futuro."
        }
        val otra = marcas.firstOrNull { it.tipo != tipo } ?: return
        val horaOtra = incidencias.filter { it.marcacionId == otra.id && it.estado == "ACEPTADA" }
            .maxByOrNull { it.fechaRevision ?: 0 }?.horaPropuesta ?: otra.fechaHora
        check(if (tipo == "ENTRADA") hora <= horaOtra else hora >= horaOtra) {
            "La salida debe ser posterior a la entrada."
        }
    }

    @Query("""
        SELECT a.* FROM asignaciones_faena a
        JOIN usuarios u ON u.id = a.usuarioId
        WHERE a.id = :asignacionId AND a.usuarioId = :usuarioId
          AND u.activo = 1 AND u.rol = 'OPERARIO'
    """)
    suspend fun obtenerAsignacionParaSalida(asignacionId: Long?, usuarioId: String): AsignacionFaena?

    @Transaction
    suspend fun registrarSiguienteMarcacion(
        usuarioId: String,
        fechaHora: Long,
        marcacionValidada: Boolean = false,
        tipoEsperado: String? = null,
        faenaValidadaId: Long? = null,
        bluetoothSimulado: Boolean = false
    ): Asistencia {

        val ultima = obtenerUltimaAsistencia(usuarioId)

        val tipo = when (ultima?.tipo) {
            "ENTRADA" -> "SALIDA"
            "SALIDA", null -> "ENTRADA"
            else -> throw IllegalStateException(
                "Tipo de asistencia no válido."
            )
        }

        if (tipoEsperado != null && tipo != tipoEsperado) {
            throw IllegalStateException("La jornada cambió de estado. Vuelve a revisar la marcación.")
        }

        check(esOperarioActivo(usuarioId)) { "La cuenta del operario está inactiva." }
        check(ultima == null || fechaHora >= ultima.fechaHora) {
            "Revisa la fecha y hora del teléfono antes de marcar."
        }
        check(marcacionValidada) {
            if (tipo == "ENTRADA") {
                "Verifica Bluetooth y GPS antes de registrar la entrada."
            } else {
                "Verifica Bluetooth y GPS antes de registrar la salida."
            }
        }

        val asignacion = if (tipo == "ENTRADA") {
            checkNotNull(obtenerAsignacionActiva(usuarioId)) { "Necesitas una faena activa para marcar." }
        } else {
            checkNotNull(obtenerAsignacionParaSalida(ultima?.asignacionId, usuarioId)) {
                "La faena de entrada no está disponible. Solicita una justificación en Historial."
            }
        }
        check(asignacion.faenaId == faenaValidadaId) {
            "La faena de la marcación cambió. Vuelve a verificar la ubicación."
        }
        val asistencia = Asistencia(
            usuarioId = usuarioId,
            fechaHora = fechaHora,
            tipo = tipo,
            metodoRegistro = when {
                tipo == "SALIDA" -> "SALIDA"
                bluetoothSimulado -> "DEMO_BLE_SIMULADO_GPS"
                else -> "DEMO_BLE_GPS"
            },
            asignacionId = asignacion.id,
            uuid = UUID.randomUUID().toString(),
            jornada = if (tipo == "ENTRADA") fechaHora else ultima?.jornada ?: ultima?.fechaHora,
            estadoSincronizacion = "PENDIENTE"
        )

        registrarAsistencia(asistencia)

        return asistencia
    }
}

data class MarcacionPendiente(
    val id: Long,
    val uuid: String?,
    val tipo: String,
    val fechaHora: Long,
    val jornada: Long?,
    val metodoRegistro: String,
    val faenaId: Long?
)
