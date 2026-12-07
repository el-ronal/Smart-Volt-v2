package com.example.smartvolt.util

import java.text.SimpleDateFormat
import com.example.smartvolt.modelo.Asistencia
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FechaHoraUtils {

    fun inicioDia(fecha: Long): Long = Calendar.getInstance().apply {
        timeInMillis = fecha
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun sumarDias(fecha: Long, dias: Int): Long = Calendar.getInstance().apply {
        timeInMillis = fecha
        add(Calendar.DAY_OF_MONTH, dias)
    }.timeInMillis

    fun agruparJornadas(marcas: List<Asistencia>): Map<Long, List<Asistencia>> {
        var entrada: Asistencia? = null
        return marcas.sortedWith(compareBy(Asistencia::fechaHora, Asistencia::id)).groupBy { marca ->
            val jornada = marca.jornada ?: if (marca.tipo == "SALIDA") {
                entrada?.jornada ?: entrada?.fechaHora ?: marca.fechaHora
            } else marca.fechaHora
            entrada = marca.takeIf { it.tipo == "ENTRADA" }
            jornada
        }
    }

    fun formatearFechaHora(fechaHora: Long): String {
        val formato = SimpleDateFormat(
            "dd/MM/yyyy - HH:mm",
            Locale.forLanguageTag("es-CL")
        )

        return formato.format(Date(fechaHora))
    }
}
