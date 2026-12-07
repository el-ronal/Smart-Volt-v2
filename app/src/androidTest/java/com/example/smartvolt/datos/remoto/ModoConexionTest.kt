package com.example.smartvolt.datos.remoto

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.smartvolt.datos.local.AppDataBase
import com.example.smartvolt.modelo.Usuario
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModoConexionTest {
    @Test
    fun unUsuarioLocalNoApareceEnLaCopiaDeRailway() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val anterior = GestorModoConexion.obtenerModo(context)
        val usuario = Usuario(UUID.randomUUID().toString(), "", "Prueba", "Operario", "OPERARIO")
        val local = AppDataBase.obtenerBaseDatos(context, ModoConexion.LOCAL).usuarioDAO()
        try {
            GestorModoConexion.guardarModo(context, ModoConexion.LOCAL)
            assertNull(DirectorioRemoto.obtener(context))
            local.agregarUsuario(usuario)
            GestorModoConexion.guardarModo(context, ModoConexion.RAILWAY)
            assertNull(AppDataBase.obtenerBaseDatos(context).usuarioDAO().obtenerUsuarioPorId(usuario.id))
            GestorModoConexion.guardarModo(context, ModoConexion.LOCAL)
            assertEquals(usuario, AppDataBase.obtenerBaseDatos(context).usuarioDAO().obtenerUsuarioPorId(usuario.id))
        } finally {
            GestorModoConexion.guardarModo(context, anterior)
            local.eliminarUsuario(usuario)
        }
    }
}
