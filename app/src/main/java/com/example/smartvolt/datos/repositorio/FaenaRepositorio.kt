package com.example.smartvolt.datos.repositorio

import com.example.smartvolt.datos.local.dao.FaenaDAO
import com.example.smartvolt.datos.remoto.DirectorioRemoto
import com.example.smartvolt.modelo.Faena
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FaenaRepositorio(
    private val faenaDAO: FaenaDAO,
    private val directorio: DirectorioRemoto? = null,
    private val administradorId: String = ""
) {

    fun listarFaenas(): Flow<List<Faena>> {
        val faenas = faenaDAO.listarFaenas()
        return if (directorio == null) faenas else faenas.map { lista -> lista.filter { it.id < 0 } }
    }

    suspend fun agregarFaena(faena: Faena, uuid: String) {
        directorio?.crearFaena(administradorId, faena, uuid) ?: faenaDAO.agregarFaena(faena)
    }

    suspend fun actualizarFaena(faena: Faena) {
        directorio?.editarFaena(administradorId, faena) ?: faenaDAO.actualizarFaena(faena)
    }

    suspend fun actualizarEstado(id: Long, activa: Boolean) {
        directorio?.estadoFaena(administradorId, id, activa) ?: faenaDAO.actualizarEstado(id, activa)
    }
}
