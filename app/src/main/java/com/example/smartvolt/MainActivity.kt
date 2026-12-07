
package com.example.smartvolt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.compose.rememberNavController
import com.example.smartvolt.datos.local.AppDataBase
import com.example.smartvolt.datos.remoto.DirectorioRemoto
import com.example.smartvolt.datos.remoto.SincronizacionAsistencia
import com.example.smartvolt.ui.navigation.NavegacionPrincipal
import com.example.smartvolt.ui.view.splash.SplashSmartVoltView
import com.example.smartvolt.ui.theme.SmartVoltTheme
import com.example.smartvolt.viewmodel.LoginViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDataBase.obtenerBaseDatos(applicationContext)
        val usuarioDAO = database.usuarioDAO()

        val loginViewModel = LoginViewModel(usuarioDAO, DirectorioRemoto.obtener(applicationContext))
        SincronizacionAsistencia.iniciar(applicationContext)

        setContent {
            SmartVoltTheme {
                val navController = rememberNavController()

                // El splash aparece una vez al abrir la app, sin cambiar las rutas.
                var mostrarSplash by rememberSaveable { mutableStateOf(true) }

                if (mostrarSplash) {
                    SplashSmartVoltView(onFinalizar = { mostrarSplash = false })
                } else {
                    NavegacionPrincipal(
                        navController = navController,
                        loginViewModel = loginViewModel
                    )
                }
            }
        }
    }
}
