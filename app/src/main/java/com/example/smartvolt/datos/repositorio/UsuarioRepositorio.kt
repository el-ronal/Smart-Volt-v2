
package com.example.smartvolt.datos.repositorio

import com.example.smartvolt.datos.local.dao.UsuarioDAO
import com.example.smartvolt.datos.seguridad.GestorContrasenas
import com.example.smartvolt.datos.remoto.DirectorioRemoto
import com.example.smartvolt.modelo.Usuario
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

class UsuarioRepositorio(
    private val usuarioDAO: UsuarioDAO,
    private val directorio: DirectorioRemoto? = null,
    private val administradorId: String = ""
) {

    // Listar todos los usuarios.
    fun listarUsuarios(): Flow<List<Usuario>> {
        val usuarios = usuarioDAO.listarUsuarios()
        return directorio?.let { remoto ->
            usuarios.combine(remoto.usuariosAdministrados) { lista, ids ->
                if (ids == null) lista else lista.filter { it.id in ids }
            }
        } ?: usuarios
    }

    // Buscar un usuario por su ID.
    suspend fun obtenerUsuarioPorId(id: String): Usuario? {
        return usuarioDAO.obtenerUsuarioPorId(id)
    }

    // Comprobar si un ID ya está registrado.
    suspend fun existeUsuario(id: String): Boolean {
        return directorio == null && usuarioDAO.obtenerUsuarioPorId(id) != null
    }

    // Crear un nuevo usuario.
    suspend fun crearUsuario(usuario: Usuario, clave: String): Boolean {
        if (directorio != null) {
            try {
                directorio.crearUsuario(administradorId, usuario, clave)
                return true
            } catch (_: Exception) {
                // Respaldo local si no hay conexión o token de servidor.
            }
        }
        val hash = withContext(Dispatchers.IO) { GestorContrasenas.generarHash(clave) }
        return usuarioDAO.agregarUsuario(usuario.copy(contrasenaHash = hash)) != -1L
    }

    // Actualizar los datos de un usuario.
    suspend fun actualizarUsuario(usuario: Usuario) {
        try {
            directorio?.editarUsuario(administradorId, usuario) ?: usuarioDAO.actualizarUsuario(usuario)
        } catch (_: Exception) {
            usuarioDAO.actualizarUsuario(usuario)
        }
    }

    // Eliminar un usuario.
    suspend fun eliminarUsuario(usuario: Usuario) {
        try {
            directorio?.archivarUsuario(administradorId, usuario.id) ?: usuarioDAO.eliminarUsuario(usuario)
        } catch (_: Exception) {
            usuarioDAO.eliminarUsuario(usuario)
        }
    }

    // Actualizar el estado de un usuario.
    suspend fun actualizarEstadoUsuario(
        id: String,
        activo: Boolean
    ) {
        try {
            directorio?.estadoUsuario(administradorId, id, activo) ?: usuarioDAO.actualizarEstadoUsuario(
                id = id,
                activo = activo
            )
        } catch (_: Exception) {
            usuarioDAO.actualizarEstadoUsuario(id = id, activo = activo)
        }
    }

    // Obtener el personal a cargo de un supervisor.
    fun listarPersonalPorSupervisor(
        supervisorId: String
    ): Flow<List<Usuario>> {
        return usuarioDAO.listarPersonalPorSupervisor(
            supervisorId = supervisorId
        )
    }

    // Asignar o quitar una faena.
    suspend fun asignarFaena(
        usuarioId: String,
        faenaId: Long?
    ) {
        directorio?.asignarFaena(administradorId, usuarioId, faenaId) ?: usuarioDAO.asignarFaena(
            usuarioId = usuarioId,
            faenaId = faenaId
        )
    }

    // Obtener un supervisor activo por su ID.
    suspend fun obtenerSupervisorActivo(
        supervisorId: String
    ): Usuario? {
        return usuarioDAO.obtenerSupervisorActivo(supervisorId)
    }

    // Contar todos los operarios asignados a un supervisor.
    suspend fun contarOperariosPorSupervisor(
        supervisorId: String
    ): Int {
        return usuarioDAO.contarOperariosPorSupervisor(supervisorId)
    }

    // Contar solamente los operarios activos.
    suspend fun contarOperariosActivosPorSupervisor(
        supervisorId: String
    ): Int {
        return usuarioDAO.contarOperariosActivosPorSupervisor(supervisorId)
    }
}
