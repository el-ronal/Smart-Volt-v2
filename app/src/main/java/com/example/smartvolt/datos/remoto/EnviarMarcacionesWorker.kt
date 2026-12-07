package com.example.smartvolt.datos.remoto

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.smartvolt.datos.local.AppDataBase
import com.example.smartvolt.datos.seguridad.TokenEnvio
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class EnviarMarcacionesWorker(
    context: Context,
    parametros: WorkerParameters
) : CoroutineWorker(context, parametros) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (GestorModoConexion.esModoLocal(applicationContext)) return@withContext Result.success()
        val api = ServidorAsistencia.api ?: return@withContext Result.success()
        val dao = AppDataBase.obtenerBaseDatos(applicationContext, ModoConexion.RAILWAY).asistenciaDAO()

        try {
            for (usuario in dao.usuariosConMarcacionesPendientes()) {
                val token = TokenEnvio.leer(applicationContext, usuario) ?: continue
                var requiereSesion = false
                while (!requiereSesion) {
                    val pendientes = dao.marcacionesPendientes(usuario)
                    if (pendientes.isEmpty()) break
                    for (marca in pendientes) {
                        val faena = marca.faenaId?.let {
                            when {
                                it < 0 -> -it
                                else -> null
                            }
                        }
                        val uuid = marca.uuid
                        val jornada = marca.jornada
                        if (faena == null || uuid == null || jornada == null) {
                            val motivo = if (faena == null) "REVISAR_FAENA" else "REVISAR_DATOS"
                            dao.actualizarResultadoEnvio(marca.id, motivo)
                            continue
                        }

                        val solicitud = MarcacionRemota(
                            uuid, faena, marca.tipo, marca.fechaHora, jornada, marca.metodoRegistro
                        )
                        if (GestorModoConexion.esModoLocal(applicationContext)) return@withContext Result.success()
                        val respuesta = api.registrar("Bearer $token", solicitud)
                        respuesta.errorBody()?.close()
                        val estado = when (respuesta.code()) {
                            200, 201 -> if (respuesta.body()?.coincide(usuario, solicitud) == true) {
                                "SINCRONIZADO"
                            } else "REVISAR_CONFIRMACION"
                            400 -> "REVISAR_DATOS"
                            409 -> "REVISAR_CONFLICTO"
                            422 -> "REVISAR_FAENA"
                            401, 403 -> {
                                TokenEnvio.eliminarSiCoincide(applicationContext, usuario, token)
                                requiereSesion = true
                                break
                            }
                            else -> return@withContext Result.retry()
                        }
                        dao.actualizarResultadoEnvio(marca.id, estado)
                    }
                }
            }
            Result.success()
        } catch (_: IOException) {
            Result.retry()
        } catch (_: JsonParseException) {
            Result.retry()
        }
    }
}
