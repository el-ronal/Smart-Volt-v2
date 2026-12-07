package com.example.smartvolt.datos.repositorio

import com.example.smartvolt.datos.local.dao.NotificacionDAO
import com.example.smartvolt.modelo.Notificacion
import kotlinx.coroutines.flow.Flow

class NotificacionRepositorio(
    private val dao: NotificacionDAO
) {
    fun listarPorUsuario(usuarioId: String): Flow<List<Notificacion>> = dao.listarPorUsuario(usuarioId)

    fun contarNoLeidas(usuarioId: String): Flow<Int> = dao.contarNoLeidas(usuarioId)

    suspend fun enviar(notificacion: Notificacion): Long = dao.insertar(notificacion)

    suspend fun marcarComoLeida(id: Long) = dao.marcarComoLeida(id)
}
