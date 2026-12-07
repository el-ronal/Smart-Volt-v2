package com.example.smartvolt.modelo

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "incidencias_asistencia",
    foreignKeys = [ForeignKey(
        entity = Usuario::class,
        parentColumns = ["id"],
        childColumns = ["usuarioId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("usuarioId")]
)
data class IncidenciaAsistencia(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val usuarioId: String,
    val asignacionId: Long?,
    val marcacionId: Long?,
    val jornada: Long,
    val tipo: String,
    val horaPropuesta: Long,
    val motivo: String,
    val estado: String = "PENDIENTE",
    val supervisorId: String? = null,
    val fechaRevision: Long? = null,
    val motivoRechazo: String? = null
)
