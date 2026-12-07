package com.example.smartvolt.ui.view.operario

import com.example.smartvolt.ui.theme.VerdePrincipal
import com.example.smartvolt.ui.theme.TextoSecundario
import com.example.smartvolt.ui.theme.SuperficieSuave
import com.example.smartvolt.ui.theme.Fondo
import com.example.smartvolt.ui.theme.BosqueProfundo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.smartvolt.datos.local.AppDataBase
import com.example.smartvolt.datos.remoto.SincronizacionAsistencia
import com.example.smartvolt.datos.repositorio.AsistenciaRepositorio
import com.example.smartvolt.ui.components.AccesoInicio
import com.example.smartvolt.ui.components.AccesosInicio
import com.example.smartvolt.modelo.Faena
import com.example.smartvolt.modelo.Usuario
import com.example.smartvolt.ui.components.BienvenidaInicio
import com.example.smartvolt.ui.components.MapaFaena
import com.example.smartvolt.ui.components.PanelPrincipalView
import com.example.smartvolt.ui.components.PerfilUsuarioView
import com.example.smartvolt.viewmodel.AsistenciaViewModel
import com.example.smartvolt.viewmodel.AsistenciaViewModelFactory
import kotlinx.coroutines.CancellationException

@Composable
fun InicioOperarioView(
    usuario: Usuario,
    onCerrarSesion: () -> Unit
) {
    val contexto = LocalContext.current

    val baseDatos = remember(contexto) {
        AppDataBase.obtenerBaseDatos(contexto)
    }
    val usuarioActual by remember(baseDatos, usuario.id) {
        baseDatos.usuarioDAO().observarUsuario(usuario.id)
    }.collectAsState(initial = usuario)

    val repositorio = remember(baseDatos, contexto) {
        AsistenciaRepositorio(baseDatos.asistenciaDAO()) {
            SincronizacionAsistencia.programar(contexto.applicationContext)
        }
    }

    val factory = remember(repositorio, usuario.id) {
        AsistenciaViewModelFactory(
            repositorio = repositorio,
            usuarioId = usuario.id
        )
    }

    val asistenciaViewModel: AsistenciaViewModel = viewModel(
        key = usuario.id,
        factory = factory
    )
    val estadoAsistencia by asistenciaViewModel.uiState.collectAsState()

    var faenaDeEntrada by remember(usuario.id) {
        mutableStateOf<Faena?>(null)
    }

    LaunchedEffect(
        usuario.id,
        estadoAsistencia.ultimaAsistencia?.id,
        estadoAsistencia.ultimaAsistencia?.asignacionId,
        estadoAsistencia.ultimaAsistencia?.tipo
    ) {
        val ultima = estadoAsistencia.ultimaAsistencia
        faenaDeEntrada = null
        if (ultima?.tipo == "ENTRADA") {
            try {
                val asignacion = baseDatos.asistenciaDAO()
                    .obtenerAsignacionParaSalida(ultima.asignacionId, usuario.id)
                faenaDeEntrada = asignacion?.let {
                    baseDatos.faenaDAO().obtenerFaena(it.faenaId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                faenaDeEntrada = null
            }
        }
    }

    var faenaAsignada by remember(usuario.id) {
        mutableStateOf<Faena?>(null)
    }

    var cargandoFaena by remember(usuario.id) {
        mutableStateOf(false)
    }

    var errorFaena by remember(usuario.id) {
        mutableStateOf(false)
    }

    LaunchedEffect(usuario.id, usuarioActual?.faenaId) {
        val faenaId = usuarioActual?.faenaId

        faenaAsignada = null
        errorFaena = false

        if (faenaId != null) {
            cargandoFaena = true

            try {
                baseDatos.faenaDAO().observarFaena(faenaId).collect {
                    faenaAsignada = it
                    cargandoFaena = false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorFaena = true
            } finally {
                cargandoFaena = false
            }
        } else {
            cargandoFaena = false
        }
    }

    PanelPrincipalView(
        nombreRol = "OPERARIO",
        titulo = "Bienvenido al área operativa",
        subtitulo = "Gestiona tu jornada y consulta tu asistencia.",
        modulos = listOf(
            "Marcar asistencia",
            "Mi jornada laboral",
            "Historial de asistencia",
            "Mis notificaciones"
        ),
        onCerrarSesion = onCerrarSesion,

        contenidoPersonalizado = { indice, cambiarSeccion ->
            when (indice) {
                0 -> ContenidoInicioOperario(
                    nombreUsuario = usuarioActual?.nombreCompleto ?: usuario.nombreCompleto,
                    faena = faenaAsignada,
                    cargandoFaena = cargandoFaena,
                    errorFaena = errorFaena,
                    onCambiarSeccion = cambiarSeccion
                )

                1 -> AsistenciaOperarioView(
                    viewModel = asistenciaViewModel,
                    faena = faenaAsignada,
                    faenaSalida = faenaDeEntrada
                )

                2 -> HistorialOperarioView(
                    viewModel = asistenciaViewModel,
                    baseDatos = baseDatos,
                    usuarioId = usuario.id
                )

                3 -> PerfilUsuarioView(usuarioActual ?: usuario)
            }
        }
    )
}

@Composable
private fun ContenidoInicioOperario(
    nombreUsuario: String,
    faena: Faena?,
    cargandoFaena: Boolean,
    errorFaena: Boolean,
    onCambiarSeccion: (Int) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {

        BienvenidaInicio(
            nombreUsuario = nombreUsuario,
            area = "ÁREA OPERATIVA",
            descripcion = "Consulta tu faena, controla tu asistencia y mantente al día con tu jornada laboral."
        )

        // Información de la faena
        Column(
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Text(
                text = "Mi faena asignada",
                style = MaterialTheme.typography.titleLarge,
                color = BosqueProfundo,
                fontWeight = FontWeight.Bold
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 1.dp
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(13.dp)
                ) {
                    when {
                        cargandoFaena -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                color = VerdePrincipal,
                                strokeWidth = 3.dp
                            )

                            Text(
                                text = "Consultando tu faena...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextoSecundario
                            )
                        }

                        errorFaena -> {
                            Text(
                                text = "No fue posible consultar tu faena.",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                text = "Intenta nuevamente más tarde o contacta a tu supervisor.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextoSecundario
                            )
                        }

                        faena == null -> {
                            Text(
                                text = "Sin faena asignada",
                                style = MaterialTheme.typography.titleMedium,
                                color = BosqueProfundo,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                text = "Actualmente no tienes una faena asignada. Contacta a tu supervisor o administrador.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextoSecundario
                            )
                        }

                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "FAENA ASIGNADA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextoSecundario,
                                    fontWeight = FontWeight.Bold
                                )

                                Surface(
                                    shape = RoundedCornerShape(50.dp),
                                    color = if (faena.activa) {
                                        Color(0xFFE7F3E9)
                                    } else {
                                        Color(0xFFFCEAEA)
                                    }
                                ) {
                                    Text(
                                        text = if (faena.activa) {
                                            "ACTIVA"
                                        } else {
                                            "FINALIZADA"
                                        },
                                        modifier = Modifier.padding(
                                            horizontal = 11.dp,
                                            vertical = 6.dp
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (faena.activa) {
                                            Color(0xFF2E7D5B)
                                        } else {
                                            Color(0xFFC64B4B)
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                text = faena.nombre,
                                style = MaterialTheme.typography.titleLarge,
                                color = VerdePrincipal,
                                fontWeight = FontWeight.Bold
                            )

                            FaenaDetalle(
                                etiqueta = "Ubicación",
                                valor = faena.ubicacion
                            )

                            if (faena.descripcion.isNotBlank()) {
                                FaenaDetalle(
                                    etiqueta = "Descripción",
                                    valor = faena.descripcion
                                )
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = Fondo,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    FaenaDetalle(
                                        etiqueta = "Fecha de inicio",
                                        valor = faena.fechaInicio.toString()
                                    )

                                    FaenaDetalle(
                                        etiqueta = "Fecha de término",
                                        valor = faena.fechaTermino.toString()
                                    )
                                }
                            }

                            var mostrarMapa by remember(faena.id) { mutableStateOf(false) }

                            Button(
                                onClick = { mostrarMapa = true },
                                colors = ButtonDefaults.buttonColors(containerColor = VerdePrincipal),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = "Ver mapa",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Ver ubicación en el mapa")
                            }

                            if (mostrarMapa) {
                                Dialog(
                                    onDismissRequest = { mostrarMapa = false },
                                    properties = DialogProperties(usePlatformDefaultWidth = false)
                                ) {
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        shape = RoundedCornerShape(20.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            MapaFaena(faena = faena)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                TextButton(onClick = { mostrarMapa = false }) {
                                                    Text("Cerrar")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AccesosInicio(
            accesos = listOf(
                AccesoInicio(
                    "Control de asistencia",
                    "Registra tu entrada y salida",
                    Icons.Filled.CheckCircle,
                    1
                ),
                AccesoInicio(
                    "Historial de jornadas",
                    "Consulta tus registros anteriores",
                    Icons.AutoMirrored.Filled.Assignment,
                    2
                ),
                AccesoInicio("Mi perfil", "Revisa tu información personal", Icons.Filled.Person, 3)
            ),
            onCambiarSeccion = onCambiarSeccion
        )
    }
}

@Composable
private fun FaenaDetalle(
    etiqueta: String,
    valor: String
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.labelMedium,
            color = TextoSecundario,
            fontWeight = FontWeight.Medium
        )

        Text(
            text = valor,
            style = MaterialTheme.typography.bodyMedium,
            color = BosqueProfundo,
            fontWeight = FontWeight.Medium
        )
    }
}
