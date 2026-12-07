package com.example.smartvolt.modelo

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "registros_actividad",
    foreignKeys = [
        ForeignKey(
            entity = Usuario::class,
            parentColumns = ["id"],
            childColumns = ["usuarioId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["usuarioId"]),
        Index(value = ["entidad"])
    ]
)
data class RegistroActividad(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val usuarioId: String,
    val accion: String,
    val entidad: String,
    val entidadId: String,
    val fechaHora: Long = System.currentTimeMillis(),
    val detalle: String = ""
)
