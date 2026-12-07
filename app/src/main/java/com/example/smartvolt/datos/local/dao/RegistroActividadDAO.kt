package com.example.smartvolt.datos.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.smartvolt.modelo.RegistroActividad
import kotlinx.coroutines.flow.Flow

@Dao
interface RegistroActividadDAO {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(registro: RegistroActividad): Long

    @Query("SELECT * FROM registros_actividad ORDER BY fechaHora DESC")
    fun listarTodos(): Flow<List<RegistroActividad>>

    @Query("SELECT * FROM registros_actividad WHERE usuarioId = :usuarioId ORDER BY fechaHora DESC")
    fun listarPorUsuario(usuarioId: String): Flow<List<RegistroActividad>>
}
