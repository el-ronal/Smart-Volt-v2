package com.example.smartvolt.ui.view.supervisor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.example.smartvolt.datos.local.dao.AsistenciaDAO
import com.example.smartvolt.datos.remoto.SincronizacionAsistencia
import com.example.smartvolt.modelo.Asistencia
import com.example.smartvolt.modelo.IncidenciaAsistencia
import com.example.smartvolt.modelo.Usuario
import com.example.smartvolt.ui.theme.Blanco
import com.example.smartvolt.ui.theme.Borde
import com.example.smartvolt.ui.theme.BosqueProfundo
import com.example.smartvolt.ui.theme.EstadoAdvertencia
import com.example.smartvolt.ui.theme.EstadoError
import com.example.smartvolt.ui.theme.FondoExito
import com.example.smartvolt.ui.theme.SuperficieSuave
import com.example.smartvolt.ui.theme.TextoPrincipal
import com.example.smartvolt.ui.theme.VerdePrincipal
import com.example.smartvolt.ui.theme.smartVoltTextFieldColors
import com.example.smartvolt.util.FechaHoraUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun RevisionJustificacionesView(
    dao: AsistenciaDAO,
    supervisorId: String,
    personal: List<Usuario>,
    asistencias: List<Asistencia>
) {
    val contexto = LocalContext.current.applicationContext
    val solicitudes by remember(dao, supervisorId) { dao.listarIncidenciasEquipo(supervisorId) }
        .collectAsState(initial = emptyList())
    var revision by remember { mutableStateOf<Pair<IncidenciaAsistencia, Boolean>?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Justificaciones del equipo", color = BosqueProfundo, style = MaterialTheme.typography.headlineSmall)
        if (solicitudes.isEmpty()) Text("Aún no hay solicitudes.", color = VerdePrincipal)
        solicitudes.forEach { solicitud ->
            val operario = personal.firstOrNull { it.id == solicitud.usuarioId }
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Blanco, contentColor = TextoPrincipal),
                border = BorderStroke(1.dp, Borde)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            operario?.nombreCompleto ?: solicitud.usuarioId,
                            modifier = Modifier.weight(1f),
                            color = BosqueProfundo,
                            style = MaterialTheme.typography.titleMedium
                        )
                        EstadoSolicitud(solicitud.estado)
                    }
                    Text(solicitud.tipo.lowercase().replaceFirstChar(Char::uppercase), color = VerdePrincipal)
                    val marca = asistencias.firstOrNull { it.id == solicitud.marcacionId }
                    if (marca == null) {
                        Text("Marcación faltante")
                    } else if (marca.metodoRegistro != "JUSTIFICACION") {
                        Text("Hora original: ${FechaHoraUtils.formatearFechaHora(marca.fechaHora)}")
                    }
                    Text("Hora propuesta: ${FechaHoraUtils.formatearFechaHora(solicitud.horaPropuesta)}")
                    Text(solicitud.motivo)
                    solicitud.motivoRechazo?.let { Text("Motivo del rechazo: $it") }
                    if (solicitud.estado == "PENDIENTE") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(colors = ButtonDefaults.buttonColors(containerColor = VerdePrincipal, contentColor = Blanco), onClick = { revision = solicitud to true }) { Text("Aceptar") }
                            TextButton(onClick = { revision = solicitud to false }) { Text("Rechazar", color = EstadoError) }
                        }
                    }
                }
            }
        }
    }

    revision?.let { (solicitud, aceptar) ->
        var motivo by remember(solicitud.id, aceptar) { mutableStateOf("") }
        var error by remember(solicitud.id, aceptar) { mutableStateOf<String?>(null) }
        var trabajando by remember(solicitud.id, aceptar) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        AlertDialog(
            containerColor = Blanco,
            titleContentColor = BosqueProfundo,
            textContentColor = TextoPrincipal,
            onDismissRequest = { if (!trabajando) revision = null },
            title = { Text(if (aceptar) "Aceptar justificación" else "Rechazar justificación") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (aceptar) {
                        Text("Hora propuesta: ${FechaHoraUtils.formatearFechaHora(solicitud.horaPropuesta)}")
                    } else {
                        OutlinedTextField(motivo, { motivo = it }, label = { Text("Motivo del rechazo") }, colors = smartVoltTextFieldColors())
                    }
                    error?.let { Text(it, color = EstadoError) }
                }
            },
            confirmButton = {
                Button(colors = ButtonDefaults.buttonColors(containerColor = VerdePrincipal, contentColor = Blanco), enabled = !trabajando && (aceptar || motivo.isNotBlank()), onClick = {
                    trabajando = true
                    scope.launch {
                        try {
                            dao.resolverIncidencia(solicitud.id, supervisorId, aceptar, motivo)
                            if (aceptar) SincronizacionAsistencia.programar(contexto)
                            revision = null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: IllegalStateException) {
                            error = e.message
                        } catch (e: Exception) {
                            error = "No fue posible resolver la solicitud."
                        } finally {
                            trabajando = false
                        }
                    }
                }) { Text("Confirmar") }
            },
            dismissButton = { TextButton(onClick = { revision = null }, enabled = !trabajando) { Text("Cancelar", color = VerdePrincipal) } }
        )
    }
}

@Composable
private fun EstadoSolicitud(estado: String) {
    val fondo = when (estado) {
        "PENDIENTE" -> EstadoAdvertencia.copy(alpha = 0.20f).compositeOver(Blanco)
        "ACEPTADA" -> FondoExito
        else -> SuperficieSuave
    }
    Surface(color = fondo, contentColor = BosqueProfundo, shape = MaterialTheme.shapes.extraLarge) {
        Text(
            estado.lowercase().replaceFirstChar(Char::uppercase),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium
        )
    }
}
