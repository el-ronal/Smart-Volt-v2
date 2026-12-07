
package com.example.smartvolt.datos.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.smartvolt.modelo.AsignacionFaena
import com.example.smartvolt.modelo.Usuario
import kotlinx.coroutines.flow.Flow

@Dao
interface UsuarioDAO {

    // Obtener un usuario por su ID.
    @Query("SELECT * FROM usuarios WHERE id = :id")
    suspend fun obtenerUsuarioPorId(id: String): Usuario?

    @Query("SELECT * FROM usuarios WHERE id = :id")
    fun observarUsuario(id: String): Flow<Usuario?>

    @Upsert
    suspend fun guardarUsuarioRemoto(usuario: Usuario)

    // Devuelve -1 si el ID ya existe.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun agregarUsuario(usuario: Usuario): Long

    // Actualizar los datos de un usuario.
    @Update
    suspend fun actualizarUsuario(usuario: Usuario)

    // Eliminar un usuario.
    @Delete
    suspend fun eliminarUsuario(usuario: Usuario)

    // Listar todos los usuarios.
    @Query("SELECT * FROM usuarios WHERE rol != 'ARCHIVADO' ORDER BY id ASC")
    fun listarUsuarios(): Flow<List<Usuario>>

    // Activar o desactivar un usuario.
    @Query("UPDATE usuarios SET activo = :activo WHERE id = :id")
    suspend fun actualizarEstadoUsuario(
        id: String,
        activo: Boolean
    )

    // Obtener operarios asignados a un supervisor.
    @Query("""
        SELECT * FROM usuarios
        WHERE supervisorId = :supervisorId
        AND rol = 'OPERARIO'
        ORDER BY nombreCompleto ASC
    """)
    fun listarPersonalPorSupervisor(
        supervisorId: String
    ): Flow<List<Usuario>>

    @Query("UPDATE usuarios SET faenaId = :faenaId WHERE id = :usuarioId")
    suspend fun actualizarFaena(usuarioId: String, faenaId: Long?)

    @Query("UPDATE asignaciones_faena SET fin = MAX(inicio, :fecha) WHERE usuarioId = :usuarioId AND fin IS NULL")
    suspend fun cerrarAsignacion(usuarioId: String, fecha: Long)

    @Insert
    suspend fun insertarAsignacion(asignacion: AsignacionFaena)

    @Transaction
    suspend fun asignarFaena(usuarioId: String, faenaId: Long?) {
        val usuario = checkNotNull(obtenerUsuarioPorId(usuarioId)) { "El usuario ya no existe." }
        check(usuario.rol == "OPERARIO") { "El usuario debe ser un operario." }
        reflejarAsignacion(usuario, faenaId, System.currentTimeMillis())
    }

    @Transaction
    suspend fun reflejarAsignacion(usuario: Usuario, faenaId: Long?, fecha: Long) {
        if (usuario.faenaId == faenaId) return
        cerrarAsignacion(usuario.id, fecha)
        if (faenaId != null) {
            insertarAsignacion(AsignacionFaena(usuarioId = usuario.id, faenaId = faenaId, inicio = fecha))
        }
        actualizarFaena(usuario.id, faenaId)
    }

    @Query("UPDATE usuarios SET supervisorId = NULL WHERE supervisorId = :supervisor AND id NOT IN (:ids)")
    suspend fun quitarEquipoFueraDelDirectorio(supervisor: String, ids: List<String>)

    @Query("""
    SELECT * FROM usuarios
    WHERE id = :supervisorId
    AND rol = 'SUPERVISOR'
    AND activo = 1
    """)
    suspend fun obtenerSupervisorActivo(
        supervisorId: String
    ): Usuario?

    // Contar todos los operarios asignados a un supervisor.
    @Query("""
    SELECT COUNT(*) FROM usuarios
    WHERE supervisorId = :supervisorId
    AND rol = 'OPERARIO'
    """)
    suspend fun contarOperariosPorSupervisor(
        supervisorId: String
    ): Int

    // Contar solamente los operarios activos asignados a un supervisor.
    @Query("""
    SELECT COUNT(*) FROM usuarios
    WHERE supervisorId = :supervisorId
    AND rol = 'OPERARIO'
    AND activo = 1
    """)
    suspend fun contarOperariosActivosPorSupervisor(
        supervisorId: String
    ): Int
}
