package com.example.smartvolt.datos.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.smartvolt.modelo.Incidencia
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidenciaDAO {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(incidencia: Incidencia): Long

    @Query("SELECT * FROM incidencias_seguridad ORDER BY fechaCreacion DESC")
    fun listarTodas(): Flow<List<Incidencia>>

    @Query("SELECT * FROM incidencias_seguridad WHERE faenaId = :faenaId ORDER BY fechaCreacion DESC")
    fun listarPorFaena(faenaId: Long): Flow<List<Incidencia>>

    @Query("UPDATE incidencias_seguridad SET estado = :nuevoEstado WHERE id = :id")
    suspend fun actualizarEstado(id: Long, nuevoEstado: String)
}
