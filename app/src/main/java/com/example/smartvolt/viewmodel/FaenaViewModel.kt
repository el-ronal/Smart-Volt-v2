package com.example.smartvolt.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartvolt.datos.repositorio.FaenaRepositorio
import com.example.smartvolt.datos.remoto.ErrorDirectorio
import com.example.smartvolt.modelo.Faena
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

data class FaenaUiState(
    val faenas: List<Faena> = emptyList(),
    val cargando: Boolean = true,
    val mensaje: String? = null,
    val mensajeError: String? = null
)

class FaenaViewModel(
    private val repositorio: FaenaRepositorio
) : ViewModel() {

    private val _uiState = MutableStateFlow(FaenaUiState())
    val uiState: StateFlow<FaenaUiState> = _uiState.asStateFlow()
    private val bloqueoGuardado = Mutex()
    private var borrador: Pair<Faena, String>? = null

    init {
        observarFaenas()
    }

    private fun observarFaenas() {
        viewModelScope.launch {
            try {
                repositorio.listarFaenas().collect { faenas ->
                    _uiState.value = _uiState.value.copy(
                        faenas = faenas,
                        cargando = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    cargando = false,
                    mensajeError = "No fue posible cargar las faenas."
                )
            }
        }
    }

    fun guardarFaena(faena: Faena) {
        viewModelScope.launch {
            if (!bloqueoGuardado.tryLock()) return@launch
            try {
                if (faena.id == 0L) {
                    val uuid = borrador?.takeIf { it.first == faena }?.second ?: UUID.randomUUID().toString()
                    borrador = faena to uuid
                    repositorio.agregarFaena(faena, uuid)
                    borrador = null
                    _uiState.value = _uiState.value.copy(
                        mensaje = "Faena creada correctamente."
                    )
                } else {
                    repositorio.actualizarFaena(faena)
                    _uiState.value = _uiState.value.copy(
                        mensaje = "Faena actualizada correctamente."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    mensajeError = (e as? ErrorDirectorio)?.message ?: "No fue posible guardar la faena."
                )
            } finally {
                bloqueoGuardado.unlock()
            }
        }
    }

    fun cambiarEstado(faena: Faena) {
        viewModelScope.launch {
            try {
                repositorio.actualizarEstado(
                    id = faena.id,
                    activa = !faena.activa
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    mensajeError = (e as? ErrorDirectorio)?.message ?: "No fue posible cambiar el estado."
                )
            }
        }
    }

    fun limpiarMensajes() {
        _uiState.value = _uiState.value.copy(
            mensaje = null,
            mensajeError = null
        )
    }
}
