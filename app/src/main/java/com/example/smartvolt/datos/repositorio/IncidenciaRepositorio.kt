package com.example.smartvolt.datos.repositorio

import com.example.smartvolt.datos.local.dao.IncidenciaDAO
import com.example.smartvolt.modelo.Incidencia
import kotlinx.coroutines.flow.Flow

class IncidenciaRepositorio(
    private val dao: IncidenciaDAO
) {
    fun listarTodas(): Flow<List<Incidencia>> = dao.listarTodas()

    fun listarPorFaena(faenaId: Long): Flow<List<Incidencia>> = dao.listarPorFaena(faenaId)

    suspend fun registrar(incidencia: Incidencia): Long = dao.insertar(incidencia)

    suspend fun actualizarEstado(id: Long, nuevoEstado: String) = dao.actualizarEstado(id, nuevoEstado)
}
