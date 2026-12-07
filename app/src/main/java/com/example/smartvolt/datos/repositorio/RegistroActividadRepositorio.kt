package com.example.smartvolt.datos.repositorio

import com.example.smartvolt.datos.local.dao.RegistroActividadDAO
import com.example.smartvolt.modelo.RegistroActividad
import kotlinx.coroutines.flow.Flow

class RegistroActividadRepositorio(
    private val dao: RegistroActividadDAO
) {
    fun listarTodos(): Flow<List<RegistroActividad>> = dao.listarTodos()

    fun listarPorUsuario(usuarioId: String): Flow<List<RegistroActividad>> = dao.listarPorUsuario(usuarioId)

    suspend fun registrar(registro: RegistroActividad): Long = dao.insertar(registro)
}
