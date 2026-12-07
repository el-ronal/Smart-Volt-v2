package com.example.smartvolt.ui.view.prevencionista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.example.smartvolt.modelo.Incidencia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.smartvolt.datos.local.AppDataBase
import com.example.smartvolt.datos.remoto.DirectorioRemoto
import com.example.smartvolt.datos.repositorio.FaenaRepositorio
import com.example.smartvolt.dominio.obtenerPoliticaAcceso
import com.example.smartvolt.modelo.Faena
import com.example.smartvolt.modelo.Usuario
import com.example.smartvolt.ui.components.PanelPrincipalView
import com.example.smartvolt.ui.theme.BosqueProfundo
import com.example.smartvolt.ui.theme.EstadoExitoso
import com.example.smartvolt.ui.theme.Fondo
import com.example.smartvolt.ui.theme.SuperficieSuave
import com.example.smartvolt.ui.theme.TextoSecundario
import com.example.smartvolt.ui.theme.VerdePrincipal
import com.example.smartvolt.viewmodel.FaenaViewModel
import com.example.smartvolt.viewmodel.FaenaViewModelFactory

@Composable
fun InicioPrevencionistaView(
    usuario: Usuario,
    onCerrarSesion: () -> Unit
) {
    val contexto = LocalContext.current
    val baseDatos = remember(contexto) { AppDataBase.obtenerBaseDatos(contexto) }
    val directorio = remember(contexto) { DirectorioRemoto.obtener(contexto) }
    val faenaRepositorio = remember(baseDatos, directorio, usuario.id) {
        FaenaRepositorio(baseDatos.faenaDAO(), directorio, usuario.id)
    }
    val faenaViewModel: FaenaViewModel = viewModel(
        factory = remember(faenaRepositorio) { FaenaViewModelFactory(faenaRepositorio) }
    )
    val estadoFaenas by faenaViewModel.uiState.collectAsState()
    val politica = remember(usuario.rol) { obtenerPoliticaAcceso(usuario.rol) }

    val dao = remember(baseDatos) { baseDatos.incidenciaDAO() }
    val incidencias by remember(dao) { dao.listarTodas() }.collectAsState(initial = emptyList())

    PanelPrincipalView(
        nombreRol = "PREVENCIONISTA",
        titulo = "Bienvenido, ${usuario.nombreCompleto}",
        subtitulo = "Supervisa faenas, registra incidencias y gestiona la seguridad.",
        modulos = listOf(
            "Faenas activas",
            "Incidencias de seguridad",
            "Reportes de seguridad",
            "Notificaciones"
        ),
        onCerrarSesion = onCerrarSesion,
        contenidoPersonalizado = { indice, _ ->
            when (indice) {
                0 -> SeccionFaenasPrevencionista(
                    faenas = estadoFaenas.faenas,
                    cargando = estadoFaenas.cargando
                )
                1 -> SeccionIncidenciasPrevencionista(
                    faenas = estadoFaenas.faenas,
                    incidencias = incidencias,
                    puedeRegistrar = politica.puedeRegistrarIncidenciasSeguridad(),
                    onRegistrar = { nueva -> dao.insertar(nueva) },
                    usuarioId = usuario.id
                )
                2 -> SeccionReportesPrevencionista(
                    totalFaenas = estadoFaenas.faenas.size,
                    totalIncidencias = incidencias.size
                )
                else -> SeccionNotificacionesPrevencionista()
            }
        }
    )
}

@Composable
private fun SeccionFaenasPrevencionista(
    faenas: List<Faena>,
    cargando: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Consulta de faenas (solo lectura)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BosqueProfundo
        )

        if (cargando) {
            CircularProgressIndicator(color = VerdePrincipal)
        } else if (faenas.isEmpty()) {
            Text("No hay faenas registradas.", color = TextoSecundario)
        } else {
            faenas.forEach { faena ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Fondo)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = faena.nombre,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BosqueProfundo
                        )
                        Text(
                            text = "Ubicación: ${faena.ubicacion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextoSecundario
                        )
                        Text(
                            text = "Estado: ${if (faena.activa) "Activa" else "Inactiva"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (faena.activa) EstadoExitoso else TextoSecundario
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeccionIncidenciasPrevencionista(
    faenas: List<Faena>,
    incidencias: List<Incidencia>,
    puedeRegistrar: Boolean,
    usuarioId: String,
    onRegistrar: suspend (Incidencia) -> Unit
) {
    val scope = rememberCoroutineScope()
    var guardando by remember { mutableStateOf(false) }
    var titulo by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var gravedad by remember { mutableStateOf("MEDIA") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Registro de incidencias de seguridad",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BosqueProfundo
        )

        if (puedeRegistrar) {
            OutlinedTextField(
                value = titulo,
                onValueChange = { titulo = it; error = null },
                label = { Text("Título de la incidencia") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = descripcion,
                onValueChange = { descripcion = it; error = null },
                label = { Text("Descripción") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BAJA", "MEDIA", "ALTA").forEach { nivel ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (gravedad == nivel) VerdePrincipal else SuperficieSuave,
                        onClick = { gravedad = nivel }
                    ) {
                        Text(
                            text = nivel,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            color = if (gravedad == nivel) Color.White else BosqueProfundo,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            if (error != null) {
                Text(text = error!!, color = MaterialTheme.colorScheme.error)
            }
            Text("Faena: ${faenas.firstOrNull()?.nombre ?: "Sin faenas disponibles"}")
            Button(
                enabled = !guardando && faenas.isNotEmpty(),
                onClick = {
                    if (titulo.isBlank() || descripcion.isBlank()) {
                        error = "Completa título y descripción."
                    } else {
                        val faena = faenas.firstOrNull() ?: return@Button
                        val nueva = Incidencia(faenaId = faena.id, reportadaPor = usuarioId,
                            titulo = titulo.trim(), gravedad = gravedad, descripcion = descripcion.trim())
                        guardando = true
                        scope.launch {
                            try {
                                onRegistrar(nueva)
                                titulo = ""
                                descripcion = ""
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: android.database.SQLException) {
                                error = "No se pudo guardar la incidencia."
                            } finally {
                                guardando = false
                            }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = VerdePrincipal),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Registrar incidencia")
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        incidencias.forEach { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Fondo)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "${item.titulo} (${item.gravedad})",
                        fontWeight = FontWeight.Bold,
                        color = BosqueProfundo
                    )
                    Text(
                        text = "Faena: ${faenas.find { it.id == item.faenaId }?.nombre ?: item.faenaId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextoSecundario
                    )
                    Text(
                        text = item.descripcion,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun SeccionReportesPrevencionista(
    totalFaenas: Int,
    totalIncidencias: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Reportes de seguridad",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BosqueProfundo
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Fondo)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Faenas monitoreadas: $totalFaenas", fontWeight = FontWeight.SemiBold)
                Text("Incidencias registradas: $totalIncidencias", fontWeight = FontWeight.SemiBold)
                Text(
                    "Permisos: sin acceso a gestión de usuarios ni configuración global.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextoSecundario
                )
            }
        }
    }
}

@Composable
private fun SeccionNotificacionesPrevencionista() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Notificaciones de prevención",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = BosqueProfundo
        )
        Text(
            text = "Sin alertas críticas pendientes.",
            color = TextoSecundario
        )
    }
}
