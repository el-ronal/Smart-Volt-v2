package com.example.smartvolt.modelo

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "incidencias_seguridad",
    foreignKeys = [
        ForeignKey(
            entity = Faena::class,
            parentColumns = ["id"],
            childColumns = ["faenaId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Usuario::class,
            parentColumns = ["id"],
            childColumns = ["reportadaPor"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["faenaId"]),
        Index(value = ["reportadaPor"]),
        Index(value = ["estado"])
    ]
)
data class Incidencia(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val faenaId: Long,
    val reportadaPor: String,
    val titulo: String,
    val descripcion: String,
    val gravedad: String = "MEDIA",
    val estado: String = "ABIERTA",
    val fechaCreacion: Long = System.currentTimeMillis(),
    val latitud: Double? = null,
    val longitud: Double? = null
)
