package com.example.smartvolt.datos.remoto

import android.content.Context
import com.example.smartvolt.BuildConfig
import java.util.UUID

enum class ModoConexion { LOCAL, RAILWAY }

object GestorModoConexion {
    // Una compilación para otro servidor usa su propia cola y sus propios tokens.
    internal val claveServidor: String by lazy {
        UUID.nameUUIDFromBytes(BuildConfig.RAILWAY_API_URL.toByteArray(Charsets.UTF_8)).toString()
    }

    private fun preferencias(context: Context) =
        context.getSharedPreferences("smartvolt_conexion_prefs", Context.MODE_PRIVATE)

    fun guardarModo(context: Context, modo: ModoConexion) {
        preferencias(context).edit().putString("modo", modo.name).apply()
    }

    fun obtenerModo(context: Context): ModoConexion =
        if (preferencias(context).getString("modo", null) == ModoConexion.RAILWAY.name)
            ModoConexion.RAILWAY else ModoConexion.LOCAL

    fun esModoLocal(context: Context) = obtenerModo(context) == ModoConexion.LOCAL
}
