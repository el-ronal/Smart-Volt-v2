package com.example.smartvolt.modelo

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notificaciones",
    foreignKeys = [
        ForeignKey(
            entity = Usuario::class,
            parentColumns = ["id"],
            childColumns = ["destinatarioId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["destinatarioId"]),
        Index(value = ["leida"])
    ]
)
data class Notificacion(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val destinatarioId: String,
    val titulo: String,
    val mensaje: String,
    val fechaCreacion: Long = System.currentTimeMillis(),
    val leida: Boolean = false,
    val tipo: String = "GENERAL"
)
