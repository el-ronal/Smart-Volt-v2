package com.example.smartvolt.datos.local

import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.smartvolt.datos.seguridad.GestorContrasenas

internal object UsuariosIniciales {

    fun insertar(db: SupportSQLiteDatabase) {
        insertarUsuario(db, "AD-001", "Administrador SmartVolt", "Administrador del sistema", "ADMINISTRADOR")
        insertarUsuario(db, "SU-001", "Sol Isla", "Supervisor faena", "SUPERVISOR")
        insertarUsuario(db, "PR-001", "Prevención SmartVolt", "Prevencionista de seguridad", "PREVENCIONISTA")
        insertarUsuario(db, "OP-001", "Juan Pérez", "Operador", "OPERARIO", supervisorId = "SU-001")
    }

    private fun insertarUsuario(
        db: SupportSQLiteDatabase,
        id: String,
        nombre: String,
        cargo: String,
        rol: String,
        supervisorId: String? = null
    ) {
        db.execSQL(
            """
            INSERT INTO usuarios (id, contrasenaHash, nombreCompleto, cargo, rol, activo, supervisorId)
            VALUES (?, ?, ?, ?, ?, 1, ?)
            """.trimIndent(),
            arrayOf<Any?>(id, GestorContrasenas.generarHash("123456"), nombre, cargo, rol, supervisorId)
        )
    }
}
