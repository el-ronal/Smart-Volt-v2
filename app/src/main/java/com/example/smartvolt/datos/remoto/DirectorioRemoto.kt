package com.example.smartvolt.datos.remoto

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.room.withTransaction
import com.example.smartvolt.datos.local.AppDataBase
import com.example.smartvolt.datos.seguridad.GestorContrasenas
import com.example.smartvolt.datos.seguridad.TokenEnvio
import com.example.smartvolt.modelo.Faena
import com.example.smartvolt.modelo.Usuario
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Credentials
import retrofit2.Response

class DirectorioRemoto private constructor(
    private val context: Context,
    private val baseDatos: AppDataBase,
    private val api: ApiDirectorio
) {
    private val acceso = Mutex()
    private val idsAdministrados = MutableStateFlow<Set<String>?>(null)
    val usuariosAdministrados = idsAdministrados.asStateFlow()
    private val red = checkNotNull(context.getSystemService(ConnectivityManager::class.java))

    /** Devuelve null únicamente cuando no se puede contactar con el servicio. */
    suspend fun iniciarSesion(id: String, clave: String): Usuario? = acceso.withLock {
        if (red.activeNetwork == null) return@withLock null
        val respuesta = try {
            withTimeoutOrNull(4_000) { api.iniciar(Credentials.basic(id, clave, Charsets.UTF_8)) }
        } catch (_: IOException) {
            null
        } ?: return@withLock null
        if (respuesta.code() >= 500) {
            respuesta.errorBody()?.close()
            return@withLock null
        }
        val sesion = respuesta.exigirDatos()
        check(sesion.directorio.usuarioId == id) { "La sesión recibida pertenece a otra cuenta." }
        val usuario = aplicar(sesion.directorio, clave)
        withContext(Dispatchers.IO) { TokenEnvio.guardar(context, id, sesion.token) }
        SincronizacionAsistencia.programar(context)
        usuario
    }

    suspend fun observarConexion(usuario: String) {
        callbackFlow {
            val observador = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    trySend(Unit)
                }
            }
            red.registerDefaultNetworkCallback(observador)
            awaitClose { red.unregisterNetworkCallback(observador) }
        }.conflate().collect {
            acceso.withLock {
                val token = withContext(Dispatchers.IO) { TokenEnvio.leer(context, usuario) }
                    ?: return@withLock
                try {
                    val respuesta = api.consultar("Bearer $token")
                    if (respuesta.isSuccessful && respuesta.body()?.usuarioId == usuario) {
                        val directorio = respuesta.exigirDatos()
                        aplicar(directorio)
                        SincronizacionAsistencia.programar(context)
                    } else {
                        respuesta.errorBody()?.close()
                    }
                } catch (_: IOException) {
                    // Room sigue ofreciendo la última copia si se pierde la conexión.
                } catch (_: JsonParseException) {
                    // Una respuesta inválida no reemplaza el directorio local.
                }
            }
        }
    }

    suspend fun crearUsuario(admin: String, usuario: Usuario, clave: String) =
        administrar(admin) { auth -> api.crearUsuario(auth, UsuarioNuevo(usuario.id, clave, datos(usuario))) }

    suspend fun editarUsuario(admin: String, usuario: Usuario) =
        administrar(admin) { auth -> api.editarUsuario(auth, usuario.id, datos(usuario)) }

    suspend fun archivarUsuario(admin: String, id: String) =
        administrar(admin) { auth -> api.archivarUsuario(auth, id) }

    suspend fun estadoUsuario(admin: String, id: String, activo: Boolean) =
        administrar(admin) { auth -> api.estadoUsuario(auth, id, Estado(activo)) }

    suspend fun asignarFaena(admin: String, id: String, localId: Long?) =
        administrar(admin) { auth -> api.asignarFaena(auth, id, AsignarFaena(localId?.let(::idServidor))) }

    suspend fun crearFaena(admin: String, faena: Faena, uuid: String) =
        administrar(admin) { auth -> api.crearFaena(auth, FaenaNueva(uuid, datos(faena))) }

    suspend fun editarFaena(admin: String, faena: Faena) =
        administrar(admin) { auth -> api.editarFaena(auth, idServidor(faena.id), datos(faena)) }

    suspend fun archivarFaena(admin: String, localId: Long) =
        administrar(admin) { auth -> api.archivarFaena(auth, idServidor(localId)) }

    suspend fun estadoFaena(admin: String, localId: Long, activa: Boolean) =
        administrar(admin) { auth -> api.estadoFaena(auth, idServidor(localId), Estado(activa)) }

    private suspend fun administrar(admin: String, operacion: suspend (String) -> Response<Directorio>) {
        acceso.withLock {
            val token = withContext(Dispatchers.IO) { TokenEnvio.leer(context, admin) }
                ?: throw ErrorDirectorio("Inicia sesión como administrador con conexión al servidor.")
            val directorio = try {
                operacion("Bearer $token").exigirDatos()
            } catch (_: IOException) {
                throw ErrorDirectorio("No hay conexión con el servidor. Comprueba el cambio antes de reintentar.")
            }
            check(directorio.usuarioId == admin)
            aplicar(directorio)
        }
    }

    private suspend fun aplicar(directorio: Directorio, clave: String? = null): Usuario {
        val hash = clave?.let { withContext(Dispatchers.IO) { GestorContrasenas.generarHash(it) } }
        val actor = baseDatos.withTransaction {
            val usuarioDAO = baseDatos.usuarioDAO()
            for (faena in directorio.faenas) {
                // El catálogo remoto usa IDs locales negativos para proteger las faenas históricas de Room.
                baseDatos.faenaDAO().agregarFaena(Faena(
                    -faena.id, faena.nombre, faena.ubicacion, faena.descripcion,
                    faena.fechaInicio, faena.fechaTermino, faena.activa, faena.latitud, faena.longitud
                ))
            }
            for (remoto in directorio.usuarios) {
                val anterior = usuarioDAO.obtenerUsuarioPorId(remoto.id)
                val usuario = Usuario(
                    id = remoto.id,
                    contrasenaHash = when {
                        remoto.archivado -> ""
                        remoto.id == directorio.usuarioId && hash != null -> hash
                        else -> anterior?.contrasenaHash.orEmpty()
                    },
                    nombreCompleto = remoto.nombreCompleto.ifBlank { remoto.id },
                    cargo = remoto.cargo,
                    rol = if (remoto.archivado) "ARCHIVADO" else remoto.rol,
                    activo = remoto.activo && !remoto.archivado,
                    supervisorId = remoto.supervisorId,
                    faenaId = anterior?.faenaId
                )
                usuarioDAO.guardarUsuarioRemoto(usuario)
                usuarioDAO.reflejarAsignacion(
                    usuario, remoto.faenaId?.let { -it }, remoto.asignadaDesde ?: System.currentTimeMillis()
                )
            }
            if (directorio.rol == "SUPERVISOR") {
                usuarioDAO.quitarEquipoFueraDelDirectorio(
                    directorio.usuarioId, directorio.usuarios.map { it.id }
                )
            }
            checkNotNull(usuarioDAO.obtenerUsuarioPorId(directorio.usuarioId))
        }
        if (directorio.rol == "ADMINISTRADOR") {
            idsAdministrados.value = directorio.usuarios.map { it.id }.toSet()
        }
        return actor
    }

    private fun idServidor(local: Long): Long {
        if (local >= 0) throw ErrorDirectorio("Selecciona una faena del servidor.")
        return -local
    }

    private fun datos(usuario: Usuario) =
        DatosUsuario(usuario.nombreCompleto, usuario.cargo, usuario.rol, usuario.supervisorId)

    private fun datos(faena: Faena) = DatosFaena(
        faena.nombre, faena.ubicacion, faena.descripcion, faena.fechaInicio,
        faena.fechaTermino, faena.latitud, faena.longitud
    )

    private fun <T> Response<T>.exigirDatos(): T {
        if (isSuccessful) return checkNotNull(body()) { "El servidor no devolvió los datos esperados." }
        val detalle = errorBody()?.use { cuerpo ->
            runCatching { JsonParser.parseReader(cuerpo.charStream()).asJsonObject["detail"]?.asString }.getOrNull()
        }
        throw ErrorDirectorio(when (code()) {
            401, 403 -> "Credenciales inválidas o sesión vencida. Vuelve a iniciar sesión."
            else -> detalle ?: "El servidor no pudo completar la operación."
        })
    }

    companion object {
        @Volatile private var instancia: DirectorioRemoto? = null

        fun obtener(context: Context): DirectorioRemoto? {
            if (GestorModoConexion.esModoLocal(context)) return null
            val retrofit = ServidorAsistencia.retrofit ?: return null
            return instancia ?: synchronized(this) {
                instancia ?: DirectorioRemoto(
                    context.applicationContext, AppDataBase.obtenerBaseDatos(context, ModoConexion.RAILWAY),
                    retrofit.create(ApiDirectorio::class.java)
                ).also { instancia = it }
            }
        }
    }
}

class ErrorDirectorio(message: String) : IllegalStateException(message)

