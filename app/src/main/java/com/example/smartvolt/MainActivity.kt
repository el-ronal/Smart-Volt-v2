
package com.example.smartvolt

import androidx.lifecycle.viewmodel.compose.viewModel


import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.compose.rememberNavController
import com.example.smartvolt.ui.navigation.NavegacionPrincipal
import com.example.smartvolt.ui.view.splash.SplashSmartVoltView
import com.example.smartvolt.ui.theme.SmartVoltTheme
import com.example.smartvolt.viewmodel.LoginViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            SmartVoltTheme {
                val navController = rememberNavController()

                // El splash aparece una vez al abrir la app, sin cambiar las rutas.
                var mostrarSplash by rememberSaveable { mutableStateOf(true) }

                if (mostrarSplash) {
                    SplashSmartVoltView(onFinalizar = { mostrarSplash = false })
                } else {
                    val loginViewModel: LoginViewModel = viewModel()
                    NavegacionPrincipal(
                        navController = navController,
                        loginViewModel = loginViewModel
                    )
                }
            }
        }
    }
}
