package com.example.smartvolt.ui.view.operario

import com.example.smartvolt.datos.remoto.GestorModoConexion


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.smartvolt.datos.local.AppDataBase
import com.example.smartvolt.datos.remoto.SincronizacionAsistencia
import com.example.smartvolt.modelo.Asistencia
import com.example.smartvolt.modelo.IncidenciaAsistencia
import com.example.smartvolt.ui.theme.Blanco
import com.example.smartvolt.ui.theme.Borde
import com.example.smartvolt.ui.theme.BosqueProfundo
import com.example.smartvolt.ui.theme.EstadoAdvertencia
import com.example.smartvolt.ui.theme.EstadoError
import com.example.smartvolt.ui.theme.FondoExito
import com.example.smartvolt.ui.theme.SuperficieSuave
import com.example.smartvolt.ui.theme.VerdeVolt
import com.example.smartvolt.ui.theme.TextoPrincipal
import com.example.smartvolt.ui.theme.VerdePrincipal
import com.example.smartvolt.ui.theme.smartVoltTextFieldColors
import com.example.smartvolt.util.FechaHoraUtils
import com.example.smartvolt.viewmodel.AsistenciaViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun HistorialOperarioView(viewModel: AsistenciaViewModel, baseDatos: AppDataBase, usuarioId: String) {
    val contexto = LocalContext.current
    val scope = rememberCoroutineScope()
    val estado by viewModel.uiState.collectAsState()
    val dao = baseDatos.asistenciaDAO()
    val incidencias by remember(dao, usuarioId) { dao.listarIncidencias(usuarioId) }
        .collectAsState(initial = emptyList())
    val asignaciones by remember(dao, usuarioId) { dao.listarAsignaciones(usuarioId) }
        .collectAsState(initial = emptyList())
    val faenas by remember(baseDatos) { baseDatos.faenaDAO().listarFaenas() }
        .collectAsState(initial = emptyList())
    val jornadas = remember(estado.historial) { FechaHoraUtils.agruparJornadas(estado.historial) }
    val solicitudesPorJornada = incidencias.groupBy { it.jornada }
    val clavesPorDia = (jornadas.keys + solicitudesPorJornada.keys).groupBy(FechaHoraUtils::inicioDia)
    val estados = clavesPorDia.mapValues { (_, claves) ->
        val valores = claves.map { estadoJornada(jornadas[it].orEmpty(), solicitudesPorJornada[it].orEmpty()) }
        listOf("Incompleta", "Justificada", "Completa").firstOrNull { it in valores } ?: "Sin marcaciones"
    }
    val hoy = FechaHoraUtils.inicioDia(System.currentTimeMillis())
    var dia by rememberSaveable(usuarioId) { mutableStateOf(hoy) }
    var mes by rememberSaveable(usuarioId) {
        mutableStateOf(Calendar.getInstance().apply {
            timeInMillis = hoy
            set(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis)
    }
    val calendario = Calendar.getInstance().apply { timeInMillis = mes }
    val primero = (calendario.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val dias = calendario.getActualMaximum(Calendar.DAY_OF_MONTH)
    var solicitud by rememberSaveable(usuarioId) { mutableStateOf<Long?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Historial de asistencia", color = BosqueProfundo, style = MaterialTheme.typography.headlineSmall)
        Text(
            "Marcaciones guardadas en este dispositivo: ${estado.historial.size}",
            color = VerdePrincipal
        )
        val local = GestorModoConexion.esModoLocal(contexto)
        val pendientes = estado.historial.count { it.estadoSincronizacion == "PENDIENTE" }
        val sincronizadas = estado.historial.count { it.estadoSincronizacion == "SINCRONIZADO" }
        val porRevisar = estado.historial.count { it.estadoSincronizacion.startsWith("REVISAR_") }
        val revisarFaena = estado.historial.count { it.estadoSincronizacion == "REVISAR_FAENA" }
        if (!local && (pendientes + sincronizadas + porRevisar > 0)) {
            Text(
                "Sincronizadas: $sincronizadas · Pendientes: $pendientes · Por revisar: $porRevisar",
                color = TextoPrincipal,
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (!local && (pendientes > 0 || revisarFaena > 0)) {
            Button(
                onClick = {
                    scope.launch {
                        dao.prepararReintentoFaenas(usuarioId)
                        SincronizacionAsistencia.sincronizarAhora(contexto.applicationContext)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Sincronizar ahora (${pendientes + revisarFaena})")
            }
        }
        if (!local && (porRevisar > 0)) {
            Text(
                "El reintento vuelve a enviar las marcaciones rechazadas por faena. El administrador debe confirmar primero que la faena exista y esté asignada al operario en el servidor.",
                color = EstadoError,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Blanco, contentColor = TextoPrincipal),
            border = BorderStroke(1.dp, Borde)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    TextButton(onClick = {
                        calendario.timeInMillis = mes
                        calendario.add(Calendar.MONTH, -1)
                        mes = calendario.timeInMillis
                    }) { Text("Anterior", color = VerdePrincipal) }
                    Text(formato(mes, "MMMM yyyy"), fontWeight = FontWeight.SemiBold, color = BosqueProfundo)
                    TextButton(onClick = {
                        calendario.timeInMillis = mes
                        calendario.add(Calendar.MONTH, 1)
                        mes = calendario.timeInMillis
                    }) { Text("Siguiente", color = VerdePrincipal) }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("L", "M", "X", "J", "V", "S", "D").forEach { letra ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text(letra, color = VerdePrincipal, style = MaterialTheme.typography.labelMedium) }
                    }
                }
                repeat((primero + dias + 6) / 7) { semana ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(7) { columna ->
                            val numero = semana * 7 + columna - primero + 1
                            if (numero !in 1..dias) {
                                Box(Modifier.weight(1f))
                            } else {
                                val fecha = FechaHoraUtils.sumarDias(mes, numero - 1)
                                val resumen = estados[fecha] ?: "Sin marcaciones"
                                val etiqueta = "${formato(fecha, "d MMMM yyyy")}, $resumen"
                                Surface(
                                    onClick = { dia = fecha },
                                    modifier = Modifier.weight(1f).height(40.dp)
                                        .semantics { contentDescription = etiqueta },
                                    shape = MaterialTheme.shapes.small,
                                    color = colorJornada(resumen),
                                    contentColor = BosqueProfundo,
                                    border = if (dia == fecha) BorderStroke(
                                        2.dp, VerdePrincipal
                                    ) else null
                                ) { Box(contentAlignment = Alignment.Center) { Text("$numero", fontWeight = if (dia == fecha) FontWeight.Bold else FontWeight.Normal) } }
                            }
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("Completa", "Incompleta", "Justificada").forEach { etiqueta ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(Modifier.size(12.dp), shape = MaterialTheme.shapes.small, color = colorJornada(etiqueta)) {}
                            Text(etiqueta, color = TextoPrincipal, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        Text(formato(dia, "d 'de' MMMM yyyy"), color = BosqueProfundo, style = MaterialTheme.typography.titleLarge)
        val claves = clavesPorDia[dia].orEmpty().sorted().ifEmpty { listOf(dia) }
        claves.forEach { clave ->
            val marcas = jornadas[clave].orEmpty()
            val solicitudes = solicitudesPorJornada[clave].orEmpty()
            val asignacionId = marcas.firstNotNullOfOrNull { it.asignacionId }
                ?: solicitudes.firstNotNullOfOrNull { it.asignacionId }
            val asignacion = asignaciones.firstOrNull { it.id == asignacionId }
            val faena = faenas.firstOrNull { it.id == asignacion?.faenaId }
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Blanco, contentColor = TextoPrincipal),
                border = BorderStroke(1.dp, Borde)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(estadoJornada(marcas, solicitudes), style = MaterialTheme.typography.titleMedium)
                    Text(faena?.nombre ?: "Faena sin registrar")
                    marcas.forEach { marca ->
                        val aprobada = solicitudes.filter { it.marcacionId == marca.id && it.estado == "ACEPTADA" }
                            .maxByOrNull { it.fechaRevision ?: 0 }
                        val tipo = if (marca.tipo == "ENTRADA") "Entrada" else "Salida"
                        val horaGuardada = FechaHoraUtils.formatearFechaHora(marca.fechaHora)
                        if (marca.metodoRegistro == "JUSTIFICACION") {
                            Text("$tipo justificada · $horaGuardada")
                        } else if (aprobada != null) {
                            Text("$tipo justificada", fontWeight = FontWeight.SemiBold)
                            Text("Hora original · $horaGuardada")
                        } else {
                            Text("$tipo · $horaGuardada")
                        }
                        if (marca.metodoRegistro == "DEMO_BLE_SIMULADO_GPS") {
                            Text("Bluetooth simulado")
                        }
                        val estadoEnvio = if (local) "Guardada en este dispositivo" else when (marca.estadoSincronizacion) {
                            "SINCRONIZADO" -> "Sincronizada"
                            "PENDIENTE" -> "Guardada localmente · Pendiente de envío"
                            "REVISAR_FAENA" -> "Por revisar · La faena no está registrada o asignada al operario en el servidor"
                            "REVISAR_CONFLICTO" -> "Por revisar · El servidor tiene datos distintos para esta marcación"
                            "REVISAR_DATOS" -> "Por revisar · Datos de marcación incompletos o inválidos"
                            "REVISAR_CONFIRMACION" -> "Por revisar · La confirmación del servidor no coincide"
                            else -> null
                        }
                        if (estadoEnvio != null) Text(estadoEnvio, style = MaterialTheme.typography.bodySmall)
                        if (aprobada != null &&
                            (marca.metodoRegistro != "JUSTIFICACION" || aprobada.horaPropuesta != marca.fechaHora)
                        ) {
                            Text("Hora aprobada · ${FechaHoraUtils.formatearFechaHora(aprobada.horaPropuesta)}")
                        }
                    }
                    solicitudes.forEach {
                        Text("${it.tipo.lowercase().replaceFirstChar(Char::uppercase)} · ${it.estado.lowercase()} · ${FechaHoraUtils.formatearFechaHora(it.horaPropuesta)}")
                        Text(it.motivo)
                        it.motivoRechazo?.let { razon -> Text("Motivo del rechazo: $razon") }
                    }
                    if (dia <= hoy) {
                        TextButton(onClick = { solicitud = clave }) { Text("Solicitar justificación", color = VerdePrincipal) }
                    }
                }
            }
        }
    }

    solicitud?.let { clave ->
        DialogoJustificacion(
            jornada = clave,
            marcas = jornadas[clave].orEmpty(),
            cerrar = { solicitud = null },
            guardar = { tipo, hora, motivo -> dao.solicitarIncidencia(usuarioId, clave, tipo, hora, motivo) }
        )
    }
}

private fun colorJornada(estado: String) = when (estado) {
    "Justificada" -> VerdeVolt.copy(alpha = 0.48f).compositeOver(Blanco)
    "Incompleta" -> EstadoAdvertencia.copy(alpha = 0.20f).compositeOver(Blanco)
    "Completa" -> FondoExito
    else -> SuperficieSuave
}

private fun estadoJornada(marcas: List<Asistencia>, solicitudes: List<IncidenciaAsistencia>): String =
    when {
        marcas.isEmpty() -> "Sin marcaciones"
        !marcas.any { it.tipo == "ENTRADA" } || !marcas.any { it.tipo == "SALIDA" } -> "Incompleta"
        solicitudes.any { it.estado == "ACEPTADA" } -> "Justificada"
        else -> "Completa"
    }

private fun formato(fecha: Long, patron: String): String =
    SimpleDateFormat(patron, Locale.forLanguageTag("es-CL")).format(Date(fecha))

@Composable
private fun DialogoJustificacion(
    jornada: Long,
    marcas: List<Asistencia>,
    cerrar: () -> Unit,
    guardar: suspend (String, Long, String) -> Unit
) {
    var tipo by rememberSaveable(jornada) { mutableStateOf("ENTRADA") }
    var hora by rememberSaveable(jornada) { mutableStateOf("") }
    var motivo by rememberSaveable(jornada) { mutableStateOf("") }
    var siguienteDia by rememberSaveable(jornada) { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        containerColor = Blanco,
        titleContentColor = BosqueProfundo,
        textContentColor = TextoPrincipal,
        onDismissRequest = { if (!trabajando) cerrar() },
        title = { Text("Solicitar justificación") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectorJustificacion("Entrada", tipo == "ENTRADA") { tipo = "ENTRADA" }
                    SelectorJustificacion("Salida", tipo == "SALIDA") { tipo = "SALIDA" }
                }
                Text(if (marcas.any { it.tipo == tipo }) "Corregir hora" else "Justificar marcación faltante")
                OutlinedTextField(hora, { hora = it }, label = { Text("Hora propuesta (HH:mm)") }, singleLine = true, colors = smartVoltTextFieldColors())
                if (tipo == "SALIDA") {
                    SelectorJustificacion("Día siguiente", siguienteDia) { siguienteDia = !siguienteDia }
                }
                OutlinedTextField(motivo, { motivo = it }, label = { Text("Motivo") }, colors = smartVoltTextFieldColors())
                error?.let { Text(it, color = EstadoError) }
            }
        },
        confirmButton = {
            Button(colors = ButtonDefaults.buttonColors(containerColor = VerdePrincipal, contentColor = Blanco), enabled = !trabajando && motivo.isNotBlank(), onClick = {
                val partes = Regex("^([01]?[0-9]|2[0-3]):([0-5][0-9])$").matchEntire(hora.trim())
                if (partes == null) {
                    error = "Ingresa la hora en formato HH:mm."
                } else {
                    val fecha = Calendar.getInstance().apply {
                        timeInMillis = FechaHoraUtils.inicioDia(jornada)
                        if (tipo == "SALIDA" && siguienteDia) add(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, partes.groupValues[1].toInt())
                        set(Calendar.MINUTE, partes.groupValues[2].toInt())
                    }.timeInMillis
                    trabajando = true
                    scope.launch {
                        try {
                            guardar(tipo, fecha, motivo)
                            cerrar()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: IllegalStateException) {
                            error = e.message
                        } catch (e: Exception) {
                            error = "No fue posible guardar la solicitud."
                        } finally {
                            trabajando = false
                        }
                    }
                }
            }) { Text("Enviar solicitud") }
        },
        dismissButton = { TextButton(onClick = cerrar, enabled = !trabajando) { Text("Cancelar", color = VerdePrincipal) } }
    )
}

@Composable
private fun SelectorJustificacion(texto: String, seleccionado: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = seleccionado,
        onClick = onClick,
        label = { Text(texto) },
        colors = FilterChipDefaults.filterChipColors(
            labelColor = VerdePrincipal,
            selectedContainerColor = VerdeVolt,
            selectedLabelColor = BosqueProfundo
        )
    )
}
