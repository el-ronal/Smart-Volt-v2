package com.example.smartvolt.modelo

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "asistencias",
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
        Index(value = ["uuid"], unique = true)
    ]
)
data class Asistencia(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val usuarioId: String,

    val fechaHora: Long,

    val tipo: String,
    // Las marcaciones de este prototipo no certifican la presencia de una baliza real.
    @ColumnInfo(defaultValue = "'LEGADO'")
    val metodoRegistro: String = "LEGADO",
    val asignacionId: Long? = null,
    val uuid: String? = null,
    val jornada: Long? = null,
    @ColumnInfo(defaultValue = "'LEGADO'")
    val estadoSincronizacion: String = "LEGADO"
)
