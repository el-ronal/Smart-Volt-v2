package com.example.smartvolt.datos.local

import androidx.sqlite.db.SupportSQLiteDatabase

/** Faenas disponibles para probar el registro con GPS y Bluetooth. */
internal object FaenasIniciales {

    fun insertar(db: SupportSQLiteDatabase) {
        insertarFaena(db, "DUOC PADRE ALONSO DE OVALLE", -33.446327, -70.657515)
        insertarFaena(db, "PLAZA CONSTITUCION", -33.441754, -70.654102)
    }

    private fun insertarFaena(db: SupportSQLiteDatabase, nombre: String, latitud: Double, longitud: Double) {
        db.execSQL(
            """
            INSERT INTO faenas
                (nombre, ubicacion, descripcion, fechaInicio, fechaTermino, activa, latitud, longitud)
            VALUES (?, 'Santiago', 'Faena inicial para pruebas de asistencia', '', '', 1, ?, ?)
            """.trimIndent(),
            arrayOf<Any?>(nombre, latitud, longitud)
        )
    }
}
