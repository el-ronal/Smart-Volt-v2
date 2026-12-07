package com.example.smartvolt.datos.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.smartvolt.datos.local.dao.AsistenciaDAO
import com.example.smartvolt.datos.local.dao.FaenaDAO
import com.example.smartvolt.datos.local.dao.UsuarioDAO
import com.example.smartvolt.modelo.AsignacionFaena
import com.example.smartvolt.modelo.IncidenciaAsistencia
import com.example.smartvolt.modelo.Asistencia
import com.example.smartvolt.modelo.Faena
import com.example.smartvolt.modelo.Usuario

@Database(
    entities = [
        Usuario::class,
        Asistencia::class,
        Faena::class,
        AsignacionFaena::class,
        IncidenciaAsistencia::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDataBase : RoomDatabase() {

    abstract fun usuarioDAO(): UsuarioDAO

    abstract fun asistenciaDAO(): AsistenciaDAO

    abstract fun faenaDAO(): FaenaDAO

    companion object {

        @Volatile
        private var INSTANCIA: AppDataBase? = null

        private val DATOS_INICIALES = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                FaenasIniciales.insertar(db)
                UsuariosIniciales.insertar(db)
            }
        }

        fun obtenerBaseDatos(context: Context): AppDataBase {
            return INSTANCIA ?: synchronized(this) {
                INSTANCIA ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDataBase::class.java,
                    "smart_volt_local.db"
                )
                    .addCallback(DATOS_INICIALES)
                    .build()
                    .also { INSTANCIA = it }
            }
        }
    }
}
