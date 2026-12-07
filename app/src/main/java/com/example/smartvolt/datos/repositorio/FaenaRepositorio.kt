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

    fun listarFaenas(): Flow<List<Faena>> = faenaDAO.listarFaenas()

    suspend fun agregarFaena(faena: Faena, uuid: String) {
        try {
            directorio?.crearFaena(administradorId, faena, uuid)
                ?: faenaDAO.agregarFaena(faena)
        } catch (_: Exception) {
            faenaDAO.agregarFaena(faena)
        }
    }

    suspend fun actualizarFaena(faena: Faena) {
        try {
            directorio?.editarFaena(administradorId, faena)
                ?: faenaDAO.actualizarFaena(faena)
        } catch (_: Exception) {
            faenaDAO.actualizarFaena(faena)
        }
    }

    suspend fun actualizarEstado(id: Long, activa: Boolean) {
        try {
            directorio?.estadoFaena(administradorId, id, activa)
                ?: faenaDAO.actualizarEstado(id, activa)
        } catch (_: Exception) {
            faenaDAO.actualizarEstado(id, activa)
        }
    }
}
