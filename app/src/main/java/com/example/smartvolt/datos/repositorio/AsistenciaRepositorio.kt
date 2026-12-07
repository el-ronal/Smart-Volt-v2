
package com.example.smartvolt.datos.repositorio

import com.example.smartvolt.datos.local.dao.AsistenciaDAO
import com.example.smartvolt.modelo.Asistencia
import kotlinx.coroutines.flow.Flow

class AsistenciaRepositorio(
    private val asistenciaDAO: AsistenciaDAO,
    private val programarSincronizacion: () -> Unit = {}
) {

    suspend fun registrarAsistencia(
        asistencia: Asistencia
    ): Long {
        return asistenciaDAO.registrarAsistencia(asistencia).also { programarSincronizacion() }
    }

    suspend fun registrarSiguienteMarcacion(
        usuarioId: String,
        fechaHora: Long,
        marcacionValidada: Boolean = false,
        tipoEsperado: String? = null, faenaValidadaId: Long? = null, bluetoothSimulado: Boolean = false
    ): Asistencia {
        return asistenciaDAO.registrarSiguienteMarcacion(
            usuarioId = usuarioId,
            fechaHora = fechaHora,
            marcacionValidada = marcacionValidada,
            tipoEsperado = tipoEsperado,
            faenaValidadaId = faenaValidadaId,
            bluetoothSimulado = bluetoothSimulado
        ).also { programarSincronizacion() }
    }

    fun listarAsistenciasPorUsuario(
        usuarioId: String
    ): Flow<List<Asistencia>> {
        return asistenciaDAO.listarAsistenciasPorUsuario(usuarioId)
    }

    suspend fun obtenerUltimaAsistencia(
        usuarioId: String
    ): Asistencia? {
        return asistenciaDAO.obtenerUltimaAsistencia(usuarioId)
    }

    fun listarAsistenciasPorSupervisor(
        supervisorId: String
    ): Flow<List<Asistencia>> {
        return asistenciaDAO.listarAsistenciasPorSupervisor(supervisorId)
    }
}
