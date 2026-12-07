package com.example.smartvolt.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.smartvolt.datos.remoto.ModoConexion
import com.example.smartvolt.datos.remoto.GestorModoConexion
import com.example.smartvolt.datos.remoto.SincronizacionAsistencia
import com.example.smartvolt.datos.local.AppDataBase


import androidx.lifecycle.viewModelScope
import com.example.smartvolt.datos.remoto.DirectorioRemoto
import com.example.smartvolt.datos.remoto.ErrorDirectorio
import com.example.smartvolt.datos.seguridad.GestorContrasenas
import com.example.smartvolt.modelo.Usuario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LoginUiState(
    val modoConexion: ModoConexion = ModoConexion.LOCAL,
    val id: String = "",
    val password: String = "",
    val cargando: Boolean = false,
    val mensajeError: String? = null,
    val usuarioLogeado: Usuario? = null
)

class LoginViewModel(private val app: Application) : AndroidViewModel(app) {
    private val _uiState = MutableStateFlow(LoginUiState(modoConexion = GestorModoConexion.obtenerModo(app)))

    fun cambiarModoConexion(modo: ModoConexion) {
        if (!_uiState.value.cargando) _uiState.update { it.copy(modoConexion = modo, mensajeError = null) }
    }

    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onIdChanged(nuevoId: String) {
        _uiState.update {
            it.copy(
                id = nuevoId,
                mensajeError = null
            )
        }
    }

    fun onPasswordChanged(nuevoPassword: String) {
        _uiState.update { it.copy(password = nuevoPassword, mensajeError = null) }
    }

    fun validarYIngresar(onExito: (Usuario) -> Unit) {

        if (_uiState.value.cargando) return
        val modo = _uiState.value.modoConexion
        val idActual = _uiState.value.id.trim()
        val passwordActual = _uiState.value.password

        if (idActual.isEmpty() || passwordActual.isEmpty()) {
            _uiState.update {
                it.copy(mensajeError = "Por favor, ingresa tu ID y contraseña.")
            }
            return
        }

        if (passwordActual.length < 6) {
            _uiState.update {
                it.copy(mensajeError = "La contraseña debe tener al menos 6 caracteres.")
            }
            return
        }

        viewModelScope.launch {

            _uiState.update {
                it.copy(cargando = true, mensajeError = null)
            }

            try {
                GestorModoConexion.guardarModo(app, modo)
                val usuario = if (modo == ModoConexion.RAILWAY) {
                    val remoto = DirectorioRemoto.obtener(app)
                        ?: throw ErrorDirectorio("Configura smartVoltRailwayUrl y recompila la app.")
                    remoto.iniciarSesion(idActual, passwordActual)
                        ?: throw ErrorDirectorio("No se pudo contactar con Railway. Revisa la conexión.")
                } else {
                    SincronizacionAsistencia.detener(app)
                    AppDataBase.obtenerBaseDatos(app, modo).usuarioDAO().obtenerUsuarioPorId(idActual)?.takeIf { candidato ->
                        candidato.activo && withContext(Dispatchers.IO) {
                            GestorContrasenas.verificar(passwordActual, candidato.contrasenaHash)
                        }
                    }
                }
                if (usuario != null) {
                    if (modo == ModoConexion.RAILWAY) SincronizacionAsistencia.iniciar(app)
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            password = "",
                            usuarioLogeado = usuario
                        )
                    }

                    onExito(usuario)

                } else {
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            mensajeError = "Credenciales inválidas o usuario no registrado."
                        )
                    }
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: ErrorDirectorio) {
                _uiState.update { it.copy(cargando = false, mensajeError = e.message) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        mensajeError = "Error de sistema. Contacta con un administrador."
                    )
                }
            }
        }
    }

    fun cerrarSesion() {
        _uiState.value = LoginUiState(modoConexion = GestorModoConexion.obtenerModo(app))
    }

}
