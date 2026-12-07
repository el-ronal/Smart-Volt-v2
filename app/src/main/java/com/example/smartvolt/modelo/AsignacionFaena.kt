package com.example.smartvolt.modelo

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "asignaciones_faena",
    foreignKeys = [ForeignKey(
        entity = Usuario::class,
        parentColumns = ["id"],
        childColumns = ["usuarioId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("usuarioId")]
)
data class AsignacionFaena(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val usuarioId: String,
    val faenaId: Long,
    val inicio: Long,
    val fin: Long? = null
)
