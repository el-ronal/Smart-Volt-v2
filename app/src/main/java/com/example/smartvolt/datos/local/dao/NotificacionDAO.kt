package com.example.smartvolt.datos.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.smartvolt.modelo.Notificacion
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificacionDAO {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(notificacion: Notificacion): Long

    @Query("SELECT * FROM notificaciones WHERE destinatarioId = :usuarioId ORDER BY fechaCreacion DESC")
    fun listarPorUsuario(usuarioId: String): Flow<List<Notificacion>>

    @Query("UPDATE notificaciones SET leida = 1 WHERE id = :id")
    suspend fun marcarComoLeida(id: Long)

    @Query("SELECT COUNT(*) FROM notificaciones WHERE destinatarioId = :usuarioId AND leida = 0")
    fun contarNoLeidas(usuarioId: String): Flow<Int>
}
